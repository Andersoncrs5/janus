package org.janus.modules.device.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.Authenticator;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.janus.modules.device.DeviceSamples.CHROME;
import static org.janus.modules.device.DeviceSamples.FIREFOX;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/device")
class DeviceControllerTest extends BaseTest {

    private static final String TOKEN = "X-Device-Token";
    private static final String FINGERPRINT = "X-Device-Fingerprint";

    /**
     * What an application on the device keeps, and says each time.
     */
    private record Client(String userAgent, Map<String, String> mark) {

        Client keeping(String deviceToken) {
            Map<String, String> kept = new HashMap<>(mark);
            kept.put(TOKEN, deviceToken);
            return new Client(userAgent, kept);
        }

        Client looking(String fingerprint) {
            Map<String, String> kept = new HashMap<>(mark);
            kept.put(FINGERPRINT, fingerprint);
            return new Client(userAgent, kept);
        }

        RequestSpecification request() {
            return BaseTest.request().header("User-Agent", userAgent).headers(mark);
        }

        ValidatableResponse logIn(TokenResponse user) {
            return request().body(new LoginUserDTO(user.user().getEmail(), PASSWORD))
                    .when().post("/v1/auth/login").then().statusCode(200);
        }
    }

    private static final Client LAPTOP = new Client(CHROME, Map.of());
    private static final Client OTHER = new Client(FIREFOX, Map.of());

    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
    }

    /**
     * Logs in for the first time with a device of its own.
     */
    private Client registered(Client client) {
        return client.keeping(client.logIn(user).extract().path("data.deviceToken"));
    }

    /**
     * Only who confirmed the e-mail gets notices.
     */
    private void confirmEmail() {
        String token = tokenIn(lastMailTo(user.user().getEmail(), "Confirm your e-mail"));
        request().body(Map.of("token", token)).when().post("/v1/auth/email-verification/complete").then().statusCode(200);
    }

    private static String tokenOf(ValidatableResponse login) {
        return login.body("data.status", equalTo("AUTHENTICATED")).extract().path("data.token");
    }

    private ValidatableResponse devices(String token, Client client, String query) {
        return as(token).headers(client.mark()).when().get("/v1/device" + query).then().statusCode(200);
    }

    private String idOf(String token, Client client) {
        return devices(token, client, "").extract().path("content.find { it.current }.id");
    }

    private static ValidatableResponse change(String token, String path) {
        return as(token).when().post("/v1/device/" + path).then();
    }

    @Nested
    @DisplayName("At a login")
    class Login {

        @Test
        @DisplayName("each new device gets a token once, and is in the list")
        void registers() {
            Client laptop = registered(LAPTOP);

            String token = tokenOf(laptop.logIn(user).body("data", not(hasKey("deviceToken"))));

            devices(token, laptop, "?name=Chrome")
                    .body("totalElements", equalTo(1))
                    .body("content[0].name", equalTo("Chrome on Windows"))
                    .body("content[0].platform", equalTo("WEB"))
                    .body("content[0].userAgent", equalTo(CHROME))
                    .body("content[0].ipAddress", equalTo("127.0.0.1"))
                    .body("content[0].current", equalTo(true))
                    .body("content[0].trustedUntil", nullValue())
                    .body("content[0].suspiciousAt", nullValue());
            as(token).when().get("/v1/session/me").then().statusCode(200)
                    .body("data.findAll { it.deviceId == '" + idOf(token, laptop) + "' }.size()", equalTo(2));
        }

        @Test
        @DisplayName("the device was seen again whenever the session goes on")
        void lastSeen() {
            Client laptop = registered(LAPTOP);
            ValidatableResponse login = laptop.logIn(user);
            String token = tokenOf(login);
            String before = devices(token, laptop, "/" + idOf(token, laptop)).extract().path("data.lastSeenAt");

            laptop.request().header("X-Forwarded-For", "203.0.113.50")
                    .body(Map.of("refreshToken", login.extract().path("data.refreshToken")))
                    .when().post("/v1/auth/refresh").then().statusCode(200)
                    .body("data", not(hasKey("deviceToken")));

            ValidatableResponse after = devices(token, laptop, "/" + idOf(token, laptop))
                    .body("data.ipAddress", equalTo("203.0.113.50"));
            assertThat(OffsetDateTime.parse(after.extract().path("data.lastSeenAt")))
                    .isAfter(OffsetDateTime.parse(before));
        }

        @Test
        @DisplayName("two users of the same browser have a device each, with one token")
        void sharedBrowser() {
            Client browser = registered(LAPTOP);
            TokenResponse sister = createUserHTTP();

            String token = tokenOf(browser.logIn(sister).body("data", not(hasKey("deviceToken"))));

            devices(token, browser, "?name=Chrome").body("content.size()", equalTo(1))
                    .body("content[0].current", equalTo(true));
            assertThat(idOf(token, browser)).isNotEqualTo(idOf(tokenOf(browser.logIn(user)), browser));
        }

        @Test
        @DisplayName("a copy of the token makes both devices suspicious, and the user hears about it")
        void copied() {
            confirmEmail();
            Client laptop = registered(LAPTOP);
            Client thief = OTHER.keeping(laptop.mark().get(TOKEN));

            String token = tokenOf(thief.logIn(user).body("data.deviceToken", notNullValue()));

            devices(token, laptop, "?isSuspicious=true&orders=name").body("content.name",
                    contains("Chrome on Windows", "Firefox on Linux"));
            assertThat(lastMailTo(user.user().getEmail(), "Was it you who logged in?").getText())
                    .contains("somebody may have copied what your device keeps");
        }
    }

    @Nested
    @DisplayName("A device that the user trusts")
    class Trusted {

        private Authenticator app;
        private Client laptop;

        @BeforeEach
        void setUp() {
            app = addAuthenticatorHTTP(user);
            laptop = LAPTOP.looking("installation-1");
        }

        private ValidatableResponse withCode(Client client, int code, Object trustDevice) {
            String mfaToken = client.logIn(user).body("data.status", equalTo("MFA_REQUIRED"))
                    .extract().path("data.mfaToken");
            Map<String, Object> body = new HashMap<>(Map.of("mfaToken", mfaToken, "code", app.recoveryCodes().get(code)));
            body.put("trustDevice", trustDevice);
            return client.request().body(body).when().post("/v1/auth/login/mfa").then().statusCode(200);
        }

        @Test
        @DisplayName("needs no second factor, and the session does not pretend that there was one")
        void skipsSecondFactor() {
            confirmEmail();
            laptop = laptop.keeping(withCode(laptop, 0, true).extract().path("data.deviceToken"));

            String token = tokenOf(laptop.logIn(user));

            devices(token, laptop, "?isTrusted=true").body("content.size()", equalTo(1))
                    .body("content[0].current", equalTo(true));
            as(token).when().get("/v1/session/me").then()
                    .body("data.find { it.current }.authenticationMethods", contains("pwd"));
            assertThat(lastMailTo(user.user().getEmail(), "Your account trusts another device").getText())
                    .contains("nobody has to give a code");
        }

        @Test
        @DisplayName("needs it again on another device, when the fingerprint changes, and after that until they trust it")
        void needsSecondFactor() {
            Client trusted = laptop.keeping(withCode(laptop, 0, true).extract().path("data.deviceToken"));

            OTHER.logIn(user).body("data.status", equalTo("MFA_REQUIRED"));
            OTHER.keeping(trusted.mark().get(TOKEN)).logIn(user).body("data.status", equalTo("MFA_REQUIRED"));

            Client changed = trusted.looking("installation-2");
            withCode(changed, 1, null);
            changed.logIn(user).body("data.status", equalTo("MFA_REQUIRED"));
        }

        @Test
        @DisplayName("is only one that the user chose with the second factor")
        void choosesWithSecondFactor() {
            laptop = laptop.keeping(withCode(laptop, 0, true).extract().path("data.deviceToken"));
            String oneFactor = tokenOf(laptop.logIn(user));
            String id = idOf(oneFactor, laptop);

            change(oneFactor, id + "/trust").statusCode(403).body("code", equalTo("mfa_required"));

            String twoFactors = as(oneFactor).body(Map.of("password", PASSWORD, "code", app.recoveryCodes().get(1)))
                    .when().post("/v1/auth/step-up").then().statusCode(200).extract().path("data.token");
            change(twoFactors, id + "/trust").statusCode(200).body("data.trustedUntil", notNullValue());
        }

        @Test
        @DisplayName("needs the second factor when the user stops trusting it")
        void endsTrust() {
            ValidatableResponse login = withCode(laptop, 0, true);
            laptop = laptop.keeping(login.extract().path("data.deviceToken"));
            String token = login.extract().path("data.token");

            as(token).headers(laptop.mark()).when().delete("/v1/device/" + idOf(token, laptop) + "/trust").then()
                    .statusCode(200)
                    .body("data.trustedUntil", nullValue())
                    .body("data.current", equalTo(true));

            laptop.logIn(user).body("data.status", equalTo("MFA_REQUIRED"));
        }

        @Test
        @DisplayName("needs it after the password changes")
        void otherPassword() {
            ValidatableResponse login = withCode(laptop, 0, true);
            laptop = laptop.keeping(login.extract().path("data.deviceToken"));

            as(login.extract().path("data.token").toString())
                    .body(Map.of("currentPassword", PASSWORD, "password", "another horse and battery",
                            "code", app.recoveryCodes().get(1)))
                    .when().put("/v1/auth/password").then().statusCode(200);

            laptop.request().body(new LoginUserDTO(user.user().getEmail(), "another horse and battery"))
                    .when().post("/v1/auth/login").then().statusCode(200)
                    .body("data.status", equalTo("MFA_REQUIRED"));
        }

        @Test
        @DisplayName("needs a recent login to become one")
        void recentLogin() {
            String id = idOf(user.token(), LAPTOP.keeping(user.deviceToken()));
            loggedInAnHourAgo(user);

            change(user.token(), id + "/trust").statusCode(401)
                    .header("WWW-Authenticate", containsString("insufficient_user_authentication"));
        }
    }

    @Nested
    @DisplayName("The user")
    class Owner {

        @Test
        @DisplayName("gives a device a name")
        void renames() {
            Client laptop = registered(LAPTOP);
            String token = tokenOf(laptop.logIn(user));

            as(token).headers(laptop.mark()).body(Map.of("name", " Work laptop ")).when()
                    .patch("/v1/device/" + idOf(token, laptop)).then().statusCode(200)
                    .body("data.name", equalTo("Work laptop"));
            as(token).body(Map.of("name", " ")).when()
                    .patch("/v1/device/" + idOf(token, laptop)).then().statusCode(400);
        }

        @Test
        @DisplayName("throws a device out: its sessions end, it stays in the history, and comes back as another one")
        void revokes() {
            confirmEmail();
            Client phone = registered(OTHER);
            String onPhone = tokenOf(phone.logIn(user));
            String id = idOf(onPhone, phone);

            change(user.token(), id + "/revoke").statusCode(200).body("data.revokedAt", notNullValue());

            as(onPhone).when().get("/v1/device").then().statusCode(401);
            as(user).when().get("/v1/device").then().statusCode(200);
            devices(user.token(), phone, "?isRevoked=true").body("content.id", contains(id));
            devices(user.token(), phone, "?isRevoked=false").body("content.id", not(hasItem(id)));
            change(user.token(), id + "/trust").statusCode(409).body("code", equalTo("device_revoked"));

            tokenOf(phone.logIn(user).body("data.deviceToken", notNullValue()));
            devices(user.token(), phone, "?isSuspicious=true").body("content.size()", equalTo(1))
                    .body("content[0].id", not(equalTo(id)));
            assertThat(lastMailTo(user.user().getEmail(), "Was it you who logged in?").getText())
                    .contains("It was with a device that you threw out.");
        }

        @Test
        @DisplayName("forgets a device: its sessions end, and nothing of it is left")
        void forgets() {
            Client phone = registered(OTHER);
            String onPhone = tokenOf(phone.logIn(user));
            String id = idOf(onPhone, phone);

            as(user).when().delete("/v1/device/" + id).then().statusCode(200);

            as(onPhone).when().get("/v1/device").then().statusCode(401);
            as(user).when().get("/v1/device/" + id).then().statusCode(404);
            phone.logIn(user).body("data.deviceToken", notNullValue());
            devices(user.token(), phone, "?isSuspicious=true").body("content.size()", equalTo(0));
        }

        @Test
        @DisplayName("does not see or touch the devices of anybody else")
        void ofOthers() {
            Client laptop = registered(LAPTOP);
            String id = idOf(tokenOf(laptop.logIn(user)), laptop);
            TokenResponse stranger = createUserHTTP();

            devices(stranger.token(), laptop, "").body("content.id", not(hasItem(id)));
            as(stranger).when().get("/v1/device/" + id).then().statusCode(404);
            as(stranger).body(Map.of("name", "mine")).when().patch("/v1/device/" + id).then().statusCode(404);
            as(stranger).when().delete("/v1/device/" + id).then().statusCode(404);
            as(stranger).when().delete("/v1/device/" + id + "/trust").then().statusCode(404);
            change(stranger.token(), id + "/trust").statusCode(404);
            change(stranger.token(), id + "/revoke").statusCode(404);
        }
    }

    @Nested
    @DisplayName("An operator")
    class Operator {

        @Test
        @DisplayName("finds the devices of anybody, and throws one out")
        void administers() {
            Client laptop = registered(LAPTOP);
            String onLaptop = tokenOf(laptop.logIn(user));
            String id = idOf(onLaptop, laptop);
            TokenResponse operator = createOperatorHTTP("devices:read", "devices:revoke");
            UUID userId = user.user().getId();

            as(operator).when().get("/v1/device/user?name=Chrome&userId=" + userId).then().statusCode(200)
                    .body("content.id", contains(id))
                    .body("content[0].userId", equalTo(userId.toString()));

            change(operator.token(), "user/" + userId + "/" + id + "/revoke").statusCode(200)
                    .body("data.revokedAt", notNullValue());
            as(onLaptop).when().get("/v1/device").then().statusCode(401);
        }

        @Test
        @DisplayName("needs the permission for each of them")
        void needsPermission() {
            as(user).when().get("/v1/device/user").then().statusCode(403);
            change(createOperatorHTTP("devices:read").token(),
                    "user/" + user.user().getId() + "/" + UUID.randomUUID() + "/revoke").statusCode(403);
        }

        @Test
        @DisplayName("cannot throw out the device of who can do more")
        void stronger() {
            UUID master = loginMasterHTTP().user().getId();

            change(createOperatorHTTP("devices:revoke").token(),
                    "user/" + master + "/" + UUID.randomUUID() + "/revoke").statusCode(403);
        }
    }
}
