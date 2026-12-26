package org.janus.modules.scim.adapter.in.web;

import io.restassured.RestAssured;
import io.restassured.config.EncoderConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;

/**
 * Another system, which only knows the protocol and has a token.
 */
record ScimClient(String token) {

    static final String JSON = "application/scim+json";
    static final String USERS = "/scim/v2/Users";
    static final String GROUPS = "/scim/v2/Groups";

    private static final RestAssuredConfig CONFIG = RestAssuredConfig.config().encoderConfig(
            EncoderConfig.encoderConfig().encodeContentTypeAs(JSON, ContentType.JSON));

    static RequestSpecification anybody() {
        return RestAssured.given().config(CONFIG).accept(JSON).contentType(JSON);
    }

    RequestSpecification request() {
        return anybody().header("Authorization", "Bearer " + token);
    }

    ValidatableResponse post(String path, String body) {
        return request().body(body).post(path).then();
    }

    ValidatableResponse put(String path, String body) {
        return request().body(body).put(path).then();
    }

    /**
     * @param operations in JSON, separated by commas
     */
    ValidatableResponse patch(String path, String operations) {
        return request().body("""
                {"schemas": ["urn:ietf:params:scim:api:messages:2.0:PatchOp"], "Operations": [%s]}"""
                .formatted(operations)).patch(path).then();
    }

    ValidatableResponse get(String path) {
        return request().get(path).then();
    }

    ValidatableResponse search(String path, String filter) {
        return request().queryParam("filter", filter).get(path).then();
    }

    ValidatableResponse delete(String path) {
        return request().delete(path).then();
    }

    /**
     * @return where the new resource is
     */
    String create(String path, String body) {
        return path + "/" + post(path, body).statusCode(201).extract().<String>path("id");
    }
}
