package org.janus.modules.social.adapter.in.web;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.modules.social.port.out.SocialProviders;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@QuarkusTest
@Tag("integration")
@DisplayName("SocialLoginController")
class SocialLoginControllerTest extends BaseTest {

    private static final String PATH = "/v1/social-login";

    @InjectMock
    SocialProviders providers;

    @Inject
    IManageSocialLoginsUseCase socialLogins;

    private TokenResponse user;
    private UUID id;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        id = socialLogins.add(user.user().getId(), new SocialProfile(
                "google", UUID.randomUUID().toString(), "ana@example.org", true, "Ana")).getData().getId();
    }

    @Test
    @DisplayName("lists the logins of the user, without how the provider calls them")
    void finds() {
        as(user).get(PATH).then()
                .statusCode(200)
                .body("data.id", contains(id.toString()))
                .body("data[0].provider", equalTo("google"))
                .body("data[0].account", equalTo("ana@example.org"))
                .body("data[0].addedAt", notNullValue())
                .body("data[0].lastUsedAt", nullValue())
                .body("data[0].keySet()", not(hasItem("subject")));

        as(createUserHTTP()).get(PATH).then().statusCode(200).body("data", empty());
    }

    @Test
    @DisplayName("lets only its user remove a login")
    void removes() {
        as(createUserHTTP()).delete(PATH + "/" + id).then().statusCode(404);

        as(user).delete(PATH + "/" + id).then().statusCode(200);

        as(user).get(PATH).then().body("data", empty());
    }

    @Test
    @DisplayName("lets operators see the logins of a user, and remove the one of an account that was taken over")
    void operators() {
        String path = PATH + "/user/" + user.user().getId();
        TokenResponse operator = createOperatorHTTP("social-logins:read", "social-logins:revoke");

        as(user).get(path).then().statusCode(403);
        as(user).delete(path + "/" + id).then().statusCode(403);

        as(operator).get(path).then().statusCode(200).body("data.account", contains("ana@example.org"));
        as(operator).get(PATH + "/user/" + UUID.randomUUID()).then().statusCode(404);
        as(operator).delete(path + "/" + id).then().statusCode(200);
        as(operator).delete(path + "/" + id).then().statusCode(404);
        as(operator).get(path).then().body("data", empty());
    }

    @Test
    @DisplayName("tells everybody at which systems people can log in, and where that begins")
    void providers() {
        SocialProvider google = mock(SocialProvider.class);
        when(google.id()).thenReturn("google");
        when(google.name()).thenReturn("Google");
        when(providers.all()).thenReturn(List.of(google));

        given().when().get("/v1/auth/provider").then()
                .statusCode(200)
                .body("data.size()", equalTo(1))
                .body("data[0].id", equalTo("google"))
                .body("data[0].name", equalTo("Google"))
                .body("data[0].loginPage", equalTo("http://localhost:8081/login/with/google"));
    }
}
