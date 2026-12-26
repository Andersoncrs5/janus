package org.janus.shared.infrastructure.security.access;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HttpMethod;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.janus.modules.oauth.OAuthClientSamples.service;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * Visits every endpoint of the application, including the ones that do not exist yet.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("Every endpoint")
class EndpointAccessTest extends BaseTest {

    @Inject
    ApiKeyRepository apiKeys;

    private record Endpoint(String method, String path, Method handler) {

        @Override
        public String toString() {
            return method + " " + path;
        }
    }

    private static List<Endpoint> endpoints() {
        List<Endpoint> endpoints = new ArrayList<>();
        for (JavaClass controller : new ClassFileImporter().importPackages("org.janus")
                .that(JavaClass.Predicates.simpleNameEndingWith("Controller"))) {
            Class<?> type = controller.reflect();
            for (Method handler : type.getDeclaredMethods()) {
                httpMethodOf(handler).ifPresent(method ->
                        endpoints.add(new Endpoint(method, pathOf(type, handler), handler)));
            }
        }
        return endpoints;
    }

    private static Optional<String> httpMethodOf(Method handler) {
        return Arrays.stream(handler.getAnnotations())
                .map(annotation -> annotation.annotationType().getAnnotation(HttpMethod.class))
                .filter(Objects::nonNull)
                .map(HttpMethod::value)
                .findFirst();
    }

    private static String pathOf(Class<?> type, Method handler) {
        String path = type.getAnnotation(Path.class).value();
        if (handler.isAnnotationPresent(Path.class)) {
            path += "/" + handler.getAnnotation(Path.class).value();
        }
        return ("/" + path).replaceAll("/+", "/").replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
    }

    private static Response call(Endpoint endpoint, String token) {
        return call(endpoint, Map.of("Authorization", "Bearer " + token));
    }

    private static Response call(Endpoint endpoint, Map<String, String> credentials) {
        RequestSpecification request = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .headers(credentials);
        if (!endpoint.method().equals("GET") && !endpoint.method().equals("DELETE")) {
            request.body("{}");
        }
        return request.request(endpoint.method(), endpoint.path());
    }

    @Test
    @DisplayName("says who may use it, and only once")
    void isMarked() {
        assertThat(endpoints()).hasSizeGreaterThan(30).allSatisfy(endpoint ->
                assertThat(Stream.of(PermitAll.class, RequiresSession.class, RequiresPermission.class)
                        .filter(endpoint.handler()::isAnnotationPresent))
                        .as(endpoint.toString())
                        .hasSize(1));
    }

    @Test
    @DisplayName("asks for a permission that exists")
    void usesKnownPermissions() {
        Set<String> known = permissionRepository.findAll().stream()
                .map(PermissionEntity::getSlug).collect(Collectors.toSet());

        assertThat(endpoints())
                .filteredOn(endpoint -> endpoint.handler().isAnnotationPresent(RequiresPermission.class))
                .extracting(endpoint -> endpoint.handler().getAnnotation(RequiresPermission.class).value())
                .isNotEmpty()
                .allSatisfy(slug -> assertThat(known).contains(slug));
    }

    @TestFactory
    @DisplayName("that is not public refuses who does not log in")
    Stream<DynamicTest> refusesAnonymous() {
        return endpoints().stream()
                .filter(endpoint -> !endpoint.handler().isAnnotationPresent(PermitAll.class))
                .map(endpoint -> dynamicTest(endpoint.toString(),
                        () -> assertThat(call(endpoint, Map.of()).statusCode()).isEqualTo(401)));
    }

    @TestFactory
    @DisplayName("that needs a permission refuses a user without it, before it reads the request")
    Stream<DynamicTest> refusesCommonUser() {
        String token = createUserHTTP().token();
        return endpoints().stream()
                .filter(endpoint -> endpoint.handler().isAnnotationPresent(RequiresPermission.class))
                .map(endpoint -> dynamicTest(endpoint.toString(),
                        () -> assertThat(call(endpoint, token).statusCode()).isEqualTo(403)));
    }

    private static boolean isSensitive(Endpoint endpoint) {
        RequiresSession session = endpoint.handler().getAnnotation(RequiresSession.class);
        RequiresPermission permission = endpoint.handler().getAnnotation(RequiresPermission.class);
        return session != null && session.recent() || permission != null && permission.recent();
    }

    @Test
    @DisplayName("that opens an account to somebody else, or breaks something for good, is sensitive")
    void sensitiveEndpoints() {
        assertThat(endpoints())
                .filteredOn(EndpointAccessTest::isSensitive)
                .extracting(endpoint -> endpoint.handler().getDeclaringClass().getSimpleName()
                        + "." + endpoint.handler().getName())
                .containsExactlyInAnyOrder(
                        "ImpersonationController.start",
                        "UserController.delete",
                        "UserController.setPassword",
                        "UserController.changeEmail",
                        "UserController.changeEmailById",
                        "PersonalDataController.copyMine",
                        "PersonalDataController.eraseMine",
                        "PersonalDataController.copy",
                        "PersonalDataController.erase",
                        "MfaController.enroll",
                        "MfaController.disable",
                        "MfaController.renewRecoveryCodes",
                        "MfaController.reset",
                        "PasskeyController.options",
                        "PasskeyController.add",
                        "PasskeyController.remove",
                        "PasskeyController.revoke",
                        "SocialLoginController.remove",
                        "SocialLoginController.revoke",
                        "DeviceController.trust",
                        "ApiKeyController.create",
                        "OAuthClientController.create",
                        "OAuthClientController.update",
                        "OAuthClientController.delete",
                        "ClientSecretController.add",
                        "SigningKeyController.revoke");
    }

    @TestFactory
    @DisplayName("that is about how the user gets in refuses an operator who acts as the user")
    Stream<DynamicTest> refusesOperators() {
        String token = as(createOperatorHTTP("users:impersonate")).body(Map.of("reason", "Ticket 4512"))
                .post("/v1/user/" + createUserHTTP().user().getId() + "/impersonation")
                .then().statusCode(201).extract().path("data.token");
        return endpoints().stream()
                .filter(endpoint -> isSensitive(endpoint) || isPersonal(endpoint))
                .map(endpoint -> dynamicTest(endpoint.toString(),
                        () -> assertThat(call(endpoint, token).statusCode()).isEqualTo(403)));
    }

    private static boolean isPersonal(Endpoint endpoint) {
        RequiresSession session = endpoint.handler().getAnnotation(RequiresSession.class);
        return session != null && session.personal();
    }

    @Test
    @DisplayName("that only asks for a session is open to an operator who acts as the user when it changes little")
    void endpointsForOperators() {
        assertThat(endpoints())
                .filteredOn(endpoint -> endpoint.handler().isAnnotationPresent(RequiresSession.class))
                .filteredOn(endpoint -> !endpoint.method().equals("GET"))
                .filteredOn(endpoint -> !isSensitive(endpoint) && !isPersonal(endpoint))
                .extracting(endpoint -> endpoint.handler().getDeclaringClass().getSimpleName()
                        + "." + endpoint.handler().getName())
                .containsExactlyInAnyOrder("AuthController.logout", "UserController.update");
    }

    @Test
    @DisplayName("lets nobody flood what everybody may write to, but for what costs little and cannot be guessed")
    void openEndpoints() {
        assertThat(endpoints())
                .filteredOn(endpoint -> endpoint.handler().isAnnotationPresent(PermitAll.class))
                .filteredOn(endpoint -> !endpoint.method().equals("GET"))
                .filteredOn(endpoint -> !endpoint.handler().isAnnotationPresent(StrictlyLimited.class))
                .extracting(endpoint -> endpoint.handler().getDeclaringClass().getSimpleName()
                        + "." + endpoint.handler().getName())
                .containsExactlyInAnyOrder(
                        "AccessController.check",
                        "AuthController.refresh",
                        "ConnectedApplicationsPageController.remove",
                        "LogoutPageController.logOut",
                        "SocialLoginsPageController.remove",
                        "PersonalDataPageController.copy",
                        "PersonalDataPageController.erase",
                        "ApplicationLogoutController.openWithForm",
                        "ApplicationLogoutPageController.logOut",
                        "AuthorizationController.openWithForm",
                        "ConsentPageController.decide",
                        "OAuthTokenController.give",
                        "TokenIntrospectionController.introspect",
                        "TokenRevocationController.revoke",
                        "UserInfoController.findWithPost",
                        "UserInfoController.findWithForm");
    }

    @TestFactory
    @DisplayName("that is sensitive asks for a recent login, even from who may do everything")
    Stream<DynamicTest> needsRecentLogin() {
        TokenResponse operator = createUserHTTP();
        initUserRole(operator.user().getId(), roleRepository.findBySlug("master").orElseThrow().getId(), null);
        loggedInAnHourAgo(operator);
        return endpoints().stream()
                .filter(EndpointAccessTest::isSensitive)
                .map(endpoint -> dynamicTest(endpoint.toString(), () -> call(endpoint, operator.token()).then()
                        .statusCode(401)
                        .body("code", equalTo("insufficient_user_authentication"))));
    }

    @TestFactory
    @DisplayName("that is only for who logged in refuses a program, even one that may do everything")
    Stream<DynamicTest> refusesPrograms() {
        TokenResponse master = loginMasterHTTP();
        Set<String> everything = permissionRepository.findAll().stream()
                .map(PermissionEntity::getSlug).collect(Collectors.toSet());
        ApiKeySecret key = ApiKeySecret.generate();
        apiKeys.insert(ApiKeySamples.keyOf(master.user().getId(), key, everything.toArray(String[]::new)));
        String token = tokenOf(register(service(everything.toArray(String[]::new)).audiences(List.of("janus"))));

        return endpoints().stream()
                .filter(endpoint -> endpoint.handler().isAnnotationPresent(RequiresSession.class)
                        || isSensitive(endpoint))
                .map(endpoint -> dynamicTest(endpoint.toString(), () -> {
                    assertThat(call(endpoint, Map.of("X-API-Key", key.text())).statusCode()).isEqualTo(403);
                    assertThat(call(endpoint, token).statusCode()).isEqualTo(403);
                }));
    }

    /**
     * @return the endpoints that change something for whoever the cookies of the browser say
     */
    private static Stream<Endpoint> usedByPages() {
        return endpoints().stream()
                .filter(endpoint -> endpoint.handler().getDeclaringClass().getSimpleName().endsWith("PageController"))
                .filter(endpoint -> !endpoint.method().equals("GET"));
    }

    private static String typeOfBody(Method handler) {
        Consumes consumes = handler.getAnnotation(Consumes.class);
        return consumes == null ? MediaType.APPLICATION_FORM_URLENCODED : consumes.value()[0];
    }

    @TestFactory
    @DisplayName("that the pages of this site use does not take anything from the pages of another")
    Stream<DynamicTest> refusesOtherSites() {
        return usedByPages().map(endpoint -> dynamicTest(endpoint.toString(), () ->
                given().header("Sec-Fetch-Site", "cross-site").contentType(typeOfBody(endpoint.handler()))
                        .when().request(endpoint.method(), endpoint.path())
                        .then().statusCode(403).body("detail", equalTo("This did not come from a page of this site"))));
    }
}
