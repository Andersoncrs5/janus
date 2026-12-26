package org.janus.modules.scim.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("/scim/v2, for who does not know Janus yet,")
class ScimDiscoveryControllerTest extends BaseTest {

    private static final String PATH = "/scim/v2/";

    private static ValidatableResponse get(String path) {
        return ScimClient.anybody().get(PATH + path).then();
    }

    @Test
    @DisplayName("says which parts of the protocol work")
    void settings() {
        get("ServiceProviderConfig")
                .statusCode(200)
                .contentType(ScimClient.JSON)
                .body("schemas", contains("urn:ietf:params:scim:schemas:core:2.0:ServiceProviderConfig"))
                .body("patch.supported", equalTo(true))
                .body("bulk.supported", equalTo(false))
                .body("filter.maxResults", equalTo(200))
                .body("etag.supported", equalTo(true))
                .body("authenticationSchemes.type", contains("oauthbearertoken"))
                .body("meta.location", endsWith(PATH + "ServiceProviderConfig"));
    }

    @Test
    @DisplayName("says which kinds of resources there are, each of them where it says")
    void types() {
        List<String> locations = get("ResourceTypes")
                .statusCode(200)
                .body("totalResults", equalTo(2))
                .body("Resources.name", contains("User", "Group"))
                .body("Resources.endpoint", contains("/Users", "/Groups"))
                .extract().path("Resources.meta.location");

        assertThat(locations).hasSize(2).allSatisfy(location ->
                get(location.substring(location.indexOf(PATH) + PATH.length())).statusCode(200)
                        .body("meta.location", equalTo(location)));
        get("ResourceTypes/Shoe").statusCode(404).contentType(ScimClient.JSON).body("status", equalTo("404"));
    }

    @Test
    @DisplayName("says which attributes they have, each kind where it says")
    void schemas() {
        List<String> locations = get("Schemas")
                .statusCode(200)
                .body("Resources.id", contains(
                        "urn:ietf:params:scim:schemas:core:2.0:User", "urn:ietf:params:scim:schemas:core:2.0:Group"))
                .body("Resources[0].attributes.find { it.name == 'userName' }.uniqueness", equalTo("server"))
                .body("Resources[0].attributes.find { it.name == 'userName' }.required", equalTo(true))
                .body("Resources[0].attributes.find { it.name == 'password' }.returned", equalTo("never"))
                .body("Resources[0].attributes.find { it.name == 'name' }.subAttributes.name",
                        contains("formatted", "givenName", "familyName"))
                .body("Resources[1].attributes.find { it.name == 'members' }.multiValued", equalTo(true))
                .extract().path("Resources.meta.location");

        assertThat(locations).hasSize(2).allSatisfy(location ->
                get(location.substring(location.indexOf(PATH) + PATH.length())).statusCode(200)
                        .body("meta.location", equalTo(location)));
        get("Schemas/urn:nothing").statusCode(404).body("status", equalTo("404"));
    }

    @Test
    @DisplayName("answers in the words of the protocol even where there is nothing")
    void nothing() {
        get("Shoes").statusCode(404).contentType(ScimClient.JSON).body("status", equalTo("404"));
        ScimClient.anybody().delete(PATH + "Schemas").then().statusCode(405).body("status", equalTo("405"));
    }
}
