package org.janus.modules.authentication.adapter.in.web;

import com.nimbusds.jwt.SignedJWT;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.support.BaseTest;
import org.janus.support.SoftwareAuthenticator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.Authenticator;
import java.text.ParseException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

@QuarkusTest
@DisplayName("A role that needs a second factor")
class RequiredSecondFactorTest extends BaseTest {

    /**
     * It is in janus.security.mfa.required-roles of the configuration of the tests.
     */
    private static final String ROLE = "needs-second-factor";

    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        initUserRole(user.user().getId(), roleRepository.findBySlug(ROLE).orElseGet(this::createRole).getId(), null);
    }

    private RoleEntity createRole() {
        RoleEntity role = createSampleRole("Needs second factor", ROLE);
        role.setSlug(ROLE);
        roleRepository.insert(role);
        initGrant(role, "users:read");
        return role;
    }

    private static RequestSpecification as(String token) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID());
    }

    @Test
    @DisplayName("lets the user do nothing with it until they add an app and confirm who they are")
    void journey() throws ParseException {
        as(user.token()).get("/v1/user").then()
                .statusCode(401)
                .body("code", equalTo("mfa_required"))
                .header("WWW-Authenticate", equalTo("Bearer realm=\"janus\", "
                        + "error=\"insufficient_user_authentication\", "
                        + "error_description=\"One of your roles needs a login with a second factor\", "
                        + "acr_values=\"urn:janus:acr:2fa\""));

        Authenticator app = addAuthenticatorHTTP(user);
        as(user.token()).get("/v1/user").then().statusCode(401);
        String token = as(user.token())
                .body(Map.of("password", PASSWORD, "code", app.recoveryCodes().getFirst()))
                .when().post("/v1/auth/step-up").then().statusCode(200).extract().path("data.token");

        as(token).get("/v1/user").then().statusCode(200);
        assertThat(SignedJWT.parse(token).getJWTClaimsSet())
                .returns("urn:janus:acr:2fa", claims -> claims.getClaim("acr"))
                .returns(List.of("needs-second-factor", "user"), claims -> claims.getClaim("groups"));
    }

    @Test
    @DisplayName("is satisfied by a passkey, which is worth two factors")
    void passkey() {
        SoftwareAuthenticator phone = addPasskeyHTTP(user);
        Map<String, Object> options = given().contentType(ContentType.JSON).post("/v1/auth/passkey/options").path("data");

        String token = given().contentType(ContentType.JSON).body(phone.get(options)).post("/v1/auth/passkey").then()
                .statusCode(200)
                .body("data.roles", hasItem(ROLE))
                .extract().path("data.token");

        as(token).get("/v1/user").then().statusCode(200);
    }

    @Test
    @DisplayName("is not in the tokens of a login with the password alone, for the services that only look at them")
    void tokens() throws ParseException {
        Response login = given().contentType(ContentType.JSON)
                .body(new LoginUserDTO(user.user().getEmail(), PASSWORD)).when().post("/v1/auth/login");

        login.then().statusCode(200).body("data.roles", empty());
        assertThat(SignedJWT.parse(login.path("data.token")).getJWTClaimsSet())
                .returns("urn:janus:acr:1fa", claims -> claims.getClaim("acr"))
                .returns(List.of(), claims -> claims.getClaim("groups"))
                .returns(List.of(), claims -> claims.getClaim("permissions"));
    }
}
