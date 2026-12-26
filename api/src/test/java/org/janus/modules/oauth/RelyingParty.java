package org.janus.modules.oauth;

import io.restassured.path.json.JsonPath;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.janus.support.Browser;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static io.restassured.RestAssured.given;

/**
 * An application that logs users in, with the browser of one of them.
 */
@RequiredArgsConstructor
public class RelyingParty {

    private static final String CALLBACK = "https://app.example.com/callback";
    /**
     * The example of RFC 7636, appendix B. The challenge for it is in {@link AuthorizationRequestSamples}.
     */
    public static final String VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";

    private final BaseTest.Application application;
    @Getter
    private final Browser browser = new Browser();

    public UUID id() {
        return application.client().getId();
    }

    public String clientId() {
        return application.client().getClientId();
    }

    public RelyingParty logIn(TokenResponse user) {
        browser.open("/login?switch=true")
                .submit(Map.of("email", user.user().getEmail(), "password", BaseTest.PASSWORD));
        return this;
    }

    /**
     * @param more parameters of the request, or other values for the ones that it always has
     * @return the page of Janus that the application sends the user to
     */
    public String loginPage(String scopes, Map<String, String> more) {
        Map<String, String> parameters = new LinkedHashMap<>(Map.of(
                "client_id", clientId(),
                "redirect_uri", CALLBACK,
                "response_type", "code",
                "scope", scopes,
                "state", "abc",
                "nonce", "n-0S6",
                "code_challenge", AuthorizationRequestSamples.CHALLENGE,
                "code_challenge_method", "S256"));
        parameters.putAll(more);
        return "/oauth2/authorize?" + parameters.entrySet().stream()
                .map(parameter -> parameter.getKey() + "="
                        + URLEncoder.encode(parameter.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    /**
     * Takes the user who is logged in to the application, which Janus has to trust.
     *
     * @return the code
     */
    public String code(String scopes) {
        String callback = browser.open(loginPage(scopes, Map.of())).goesTo();
        return callback.replaceFirst(".*[?&]code=([^&]*).*", "$1");
    }

    /**
     * @return the tokens for the user who is logged in, when Janus trusts the application
     */
    public JsonPath tokens(String scopes) {
        return exchange(code(scopes)).statusCode(200).extract().jsonPath();
    }

    /**
     * Asks for tokens as the server of the application does.
     */
    public ValidatableResponse token(Map<String, String> form) {
        return post("/oauth2/token", form);
    }

    public ValidatableResponse refresh(String refreshToken) {
        return token(Map.of("grant_type", "refresh_token", "refresh_token", refreshToken));
    }

    /**
     * Sends a form, and says which application does it.
     */
    public ValidatableResponse post(String path, Map<String, String> form) {
        RequestSpecification request = application.secret() == null
                ? given().formParam("client_id", clientId())
                : given().auth().preemptive().basic(clientId(), application.secret());
        return request.formParams(form).when().post(path).then();
    }

    /**
     * Asks Janus who the user of these tokens is.
     */
    public static ValidatableResponse userInfo(JsonPath tokens) {
        return given().header("Authorization", "Bearer " + tokens.getString("access_token"))
                .when().get("/oauth2/userinfo").then();
    }

    public ValidatableResponse exchange(String code) {
        return token(Map.of(
                "grant_type", "authorization_code",
                "code", code,
                "redirect_uri", CALLBACK,
                "code_verifier", VERIFIER));
    }
}
