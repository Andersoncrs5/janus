package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("Sessions of a user")
class SessionLimitTest extends BaseTest {

    private static final int LIMIT = 10;

    private static String login(TokenResponse user) {
        return given()
                .contentType(ContentType.JSON)
                .body(new LoginUserDTO(user.user().getEmail(), PASSWORD))
                .when().post("/v1/auth/login")
                .then().statusCode(200)
                .extract().path("data.token");
    }

    private static int whoAmI(String token) {
        return given().header("Authorization", "Bearer " + token).when().get("/v1/user/me").statusCode();
    }

    @Test
    @DisplayName("go on when the user logs in somewhere else, up to a limit that ends the least used one")
    void limit() {
        TokenResponse user = createUserHTTP();
        List<String> tokens = new ArrayList<>(List.of(user.token()));
        while (tokens.size() < LIMIT) {
            tokens.add(login(user));
        }
        assertThat(tokens).allMatch(token -> whoAmI(token) == 200);

        String oneMore = login(user);

        assertThat(whoAmI(tokens.getFirst())).isEqualTo(401);
        assertThat(tokens.subList(1, LIMIT)).allMatch(token -> whoAmI(token) == 200);
        assertThat(whoAmI(oneMore)).isEqualTo(200);
    }
}
