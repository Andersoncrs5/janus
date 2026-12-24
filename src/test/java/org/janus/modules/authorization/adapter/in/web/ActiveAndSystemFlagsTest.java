package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;

@QuarkusTest
@DisplayName("isActive and isSystem in the API")
class ActiveAndSystemFlagsTest extends BaseTest {

    private RequestSpecification asMaster() {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + loginMasterHTTP().token())
                .header("Idempotency-Key", UUID.randomUUID().toString());
    }

    @Test
    @DisplayName("a role shows both and can be turned off")
    void role() {
        String id = initRole().getId().toString();

        asMaster().get("/v1/role/" + id).then()
                .statusCode(200)
                .body("data.isActive", is(true))
                .body("data.isSystem", is(false));

        asMaster().body(Map.of("isActive", false)).patch("/v1/role/" + id).then()
                .statusCode(200)
                .body("data.isActive", is(false));
        asMaster().get("/v1/role/" + id).then().body("data.isActive", is(false));
    }

    @Test
    @DisplayName("a permission uses the same names in what it receives and in what it shows")
    void permission() {
        String id = initPermission(null).getId().toString();

        asMaster().body(Map.of("isActive", false)).patch("/v1/permission/" + id).then()
                .statusCode(200)
                .body("data.isActive", is(false))
                .body("data.isSystem", is(false))
                .body("data", not(hasKey("active")))
                .body("data", not(hasKey("system")));
    }
}
