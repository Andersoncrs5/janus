package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;

@QuarkusTest
@Tag("integration")
@DisplayName("isActive and isSystem in the API")
class ActiveAndSystemFlagsTest extends BaseTest {

    @Test
    @DisplayName("a role shows both and can be turned off")
    void role() {
        String id = initRole().getId().toString();

        as(loginMasterHTTP()).get("/v1/role/" + id).then()
                .statusCode(200)
                .body("data.isActive", is(true))
                .body("data.isSystem", is(false));

        as(loginMasterHTTP()).body(Map.of("isActive", false)).patch("/v1/role/" + id).then()
                .statusCode(200)
                .body("data.isActive", is(false));
        as(loginMasterHTTP()).get("/v1/role/" + id).then().body("data.isActive", is(false));
    }

    @Test
    @DisplayName("a permission uses the same names in what it receives and in what it shows")
    void permission() {
        String id = initPermission(null).getId().toString();

        as(loginMasterHTTP()).body(Map.of("isActive", false)).patch("/v1/permission/" + id).then()
                .statusCode(200)
                .body("data.isActive", is(false))
                .body("data.isSystem", is(false))
                .body("data", not(hasKey("active")))
                .body("data", not(hasKey("system")));
    }
}
