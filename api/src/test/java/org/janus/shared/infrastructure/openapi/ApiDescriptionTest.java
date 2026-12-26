package org.janus.shared.infrastructure.openapi;

import com.fasterxml.jackson.databind.JsonNode;
import io.quarkus.test.junit.QuarkusTest;
import org.janus.support.contract.ApiDocument;
import org.janus.support.contract.ApiDocument.Operation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nobody has to read the code of Janus to use its API.
 */
@QuarkusTest
@Tag("integration")
@Tag("contract")
@DisplayName("The description of the API")
class ApiDescriptionTest {

    private static final String JSON = "application/json";
    private static final String PROBLEM = "application/problem+json";

    @Test
    @DisplayName("says what the API is, how to get in, and what each group of endpoints is for")
    void introduction() {
        JsonNode document = ApiDocument.read().root();

        assertThat(document.at("/info/title").asText()).isEqualTo("Janus");
        assertThat(document.at("/info/description").asText()).contains("step-up", "Idempotency-Key", "problem+json");
        assertThat(namesIn(document.at("/components/securitySchemes")))
                .containsExactlyInAnyOrder("token", "apiKey", "application");
        assertThat(document.path("tags")).isNotEmpty().allSatisfy(tag ->
                assertThat(tag.path("description").asText()).as(tag.path("name").asText()).isNotBlank());
    }

    @Test
    @DisplayName("has all the parts that it talks about")
    void references() {
        JsonNode document = ApiDocument.read().root();

        // SCIM has a field with this name, which is not a text but the description of the field
        assertThat(document.findValues("$ref")).filteredOn(JsonNode::isTextual).hasSizeGreaterThan(100)
                .extracting(JsonNode::asText).allSatisfy(reference ->
                        assertThat(document.at(reference.substring(1)).isMissingNode()).as(reference).isFalse());
    }

    @ParameterizedTest
    @ValueSource(strings = {"parameters", "headers", "responses"})
    @DisplayName("talks about all the parts that it has: ")
    void parts(String kind) {
        JsonNode document = ApiDocument.read().root();

        assertThat(namesIn(document.at("/components/" + kind))).isNotEmpty().allSatisfy(name ->
                assertThat(document.findValuesAsText("$ref")).contains("#/components/" + kind + "/" + name));
    }

    @Test
    @DisplayName("says of each endpoint what it does and what it answers when all goes well")
    void endpoints() {
        ApiDocument document = ApiDocument.read();
        List<String> groups = StreamSupport.stream(document.root().path("tags").spliterator(), false)
                .map(tag -> tag.path("name").asText())
                .toList();

        assertThat(document.operations()).hasSizeGreaterThan(100).allSatisfy(operation -> {
            assertThat(operation.description().path("summary").asText()).as("summary of " + operation).isNotBlank();
            assertThat(operation.description().path("tags")).as("group of " + operation).singleElement()
                    .satisfies(tag -> assertThat(tag.asText()).isIn(groups));
            assertThat(successOf(operation)).as("success of " + operation).isNotEmpty().allSatisfy(success -> {
                JsonNode response = document.resolve(success.getValue());
                assertThat(response.path("description").asText()).isNotBlank();
                if (!List.of("204", "303").contains(success.getKey()) && !operation.path().equals("/oauth2/revoke")) {
                    assertThat(response.path("content")).isNotEmpty().allSatisfy(content ->
                            assertThat(document.resolve(content.path("schema"))).isNotEmpty());
                }
            });
        });
    }

    @Test
    @DisplayName("gives each endpoint a name of its own, for the ones who generate a client")
    void names() {
        assertThat(ApiDocument.read().operations())
                .extracting(operation -> operation.description().path("operationId").asText())
                .doesNotHaveDuplicates()
                .allMatch(name -> name.matches("[A-Z][A-Za-z]+_[a-z][A-Za-z]+"))
                .contains("Role_create", "User_findAll");
    }

    @Nested
    @DisplayName("has refusals that")
    class Refusals {

        @Test
        @DisplayName("are there for each endpoint, always with the same body")
        void refusals() {
            ApiDocument document = ApiDocument.read();

            assertThat(document.operations()).allSatisfy(operation -> {
                assertThat(namesIn(operation.responses())).as(operation.toString()).contains("429", "500", "503");
                assertThat(operation.responses().properties()).filteredOn(answer -> answer.getKey().compareTo("400") >= 0)
                        .allSatisfy(refusal -> {
                            JsonNode response = document.resolve(refusal.getValue());
                            assertThat(response.path("description").asText()).as(operation + " " + refusal.getKey())
                                    .isNotBlank();
                            if (operation.path().startsWith("/v1/")) {
                                assertThat(namesIn(response.at("/content"))).as(operation + " " + refusal.getKey())
                                        .containsExactly(PROBLEM);
                            }
                        });
            });
        }

        @Test
        @DisplayName("name the permission that the endpoint needs, and who may get in")
        void access() {
            Operation find = operation("GET", "/v1/role");
            assertThat(find.description().path("x-required-permission").asText()).isEqualTo("roles:read");
            assertThat(find.description().path("description").asText()).contains("`roles:read`");
            assertThat(schemesOf(find)).containsExactly("token", "apiKey");
            assertThat(namesIn(find.responses())).contains("401", "403");
            assertThat(find.responses().at("/403/description").asText()).contains("`roles:read`");

            Operation own = operation("GET", "/v1/session/me");
            assertThat(own.description().has("x-required-permission")).isFalse();
            assertThat(schemesOf(own)).containsExactly("token");

            Operation login = operation("POST", "/v1/auth/login");
            assertThat(login.description().path("security")).isEmpty();
            assertThat(login.responses().at("/401/description").asText()).doesNotContain("token");
        }

        @Test
        @DisplayName("warn when the endpoint asks again who the user is")
        void recentLogin() {
            Operation create = operation("POST", "/v1/api-key");

            assertThat(schemesOf(create)).containsExactly("token");
            assertThat(create.description().path("description").asText()).contains("/v1/auth/step-up");
            assertThat(create.responses().at("/401/description").asText()).contains("`insufficient_user_authentication`");
        }

        @Test
        @DisplayName("are in the words of SCIM where another system asks")
        void scim() {
            ApiDocument document = ApiDocument.read();

            assertThat(document.operations()).filteredOn(operation -> operation.path().startsWith("/scim/"))
                    .hasSizeGreaterThan(10)
                    .flatExtracting(operation -> operation.description().path("responses").properties())
                    .filteredOn(response -> response.getKey().compareTo("400") >= 0)
                    .allSatisfy(response -> assertThat(namesIn(document.resolve(response.getValue()).path("content")))
                            .as(response.toString()).containsExactly("application/scim+json"));
            JsonNode change = document.root().at("/paths/~1scim~1v2~1Users~1{id}/put/responses");
            assertThat(change.at("/412/$ref").asText()).isEqualTo("#/components/responses/ScimPreconditionFailed");
            assertThat(change.at("/400/description").asText()).contains("invalidValue").doesNotContain("errors");
        }
    }

    @Test
    @DisplayName("describes the header of the endpoints that do not run twice")
    void idempotency() {
        ApiDocument document = ApiDocument.read();
        Operation create = operation("POST", "/v1/role");

        assertThat(create.description().path("parameters")).map(document::resolve).singleElement()
                .satisfies(parameter -> {
                    assertThat(parameter.path("name").asText()).isEqualTo("Idempotency-Key");
                    assertThat(parameter.path("in").asText()).isEqualTo("header");
                    assertThat(parameter.path("required").asBoolean()).isTrue();
                });
        assertThat(namesIn(create.responses())).contains("201", "400", "409", "422");
        assertThat(namesIn(operation("GET", "/v1/role/{id}").responses())).doesNotContain("409", "422");
    }

    @Test
    @DisplayName("leaves the pages of the browser out")
    void pages() {
        assertThat(ApiDocument.read().operations()).extracting(Operation::path)
                .contains("/oauth2/authorize", "/oauth2/token")
                .doesNotContain("/login", "/account", "/oauth2/consent", "/oauth2/logout/confirm");
    }

    @Test
    @DisplayName("explains each field")
    void fields() {
        List<String> unexplained = new ArrayList<>();
        for (Map.Entry<String, JsonNode> schema : ApiDocument.read().schemas().properties()) {
            for (Map.Entry<String, JsonNode> field : schema.getValue().path("properties").properties()) {
                if (field.getValue().path("description").asText().isBlank()) {
                    unexplained.add(schema.getKey() + "." + field.getKey());
                }
            }
        }

        assertThat(unexplained).isEmpty();
    }

    private static Operation operation(String method, String path) {
        return ApiDocument.read().operations().stream()
                .filter(operation -> operation.method().equals(method) && operation.path().equals(path))
                .findFirst().orElseThrow();
    }

    private static List<Map.Entry<String, JsonNode>> successOf(Operation operation) {
        return operation.responses().properties().stream()
                .filter(answer -> answer.getKey().compareTo("400") < 0)
                .toList();
    }

    private static List<String> namesIn(JsonNode node) {
        return node.properties().stream().map(Map.Entry::getKey).toList();
    }

    private static List<String> schemesOf(Operation operation) {
        List<String> schemes = new ArrayList<>();
        operation.description().path("security").forEach(choice -> choice.fieldNames().forEachRemaining(schemes::add));
        return schemes;
    }
}
