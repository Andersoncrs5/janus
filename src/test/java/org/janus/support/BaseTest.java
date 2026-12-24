package org.janus.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.restassured.http.ContentType;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.janus.modules.authentication.adapter.in.web.LoginResponse;
import org.janus.modules.authentication.adapter.out.persistence.RefreshTokenRepositoryJdbc;
import org.janus.modules.authentication.adapter.out.persistence.SessionRepositoryJdbc;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.modules.authorization.adapter.out.persistence.RolePermissionRepositoryJdbc;
import org.janus.modules.authorization.adapter.out.persistence.RoleRepositoryJdbc;
import org.janus.modules.authorization.adapter.out.persistence.UserRoleRepositoryJdbc;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.permission.PermissionDTO;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionDTO;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.application.dto.userrole.UserRoleDTO;
import org.janus.modules.authorization.application.mapper.RoleMapper;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.modules.mfa.domain.totp.TotpSecret;
import org.janus.modules.notification.port.in.email.ISendEmailsUseCase;
import org.janus.modules.oauth.application.service.client.ClientSecretIssuer;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.modules.reliability.domain.entity.InboxEntity;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.enums.InboxStatusEnum;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.oneOf;

public class BaseTest {

    /**
     * The password of the users that {@link #createUserHTTP()} creates.
     */
    protected static final String PASSWORD = "correct horse battery staple";

    @Inject
    protected RoleMapper roleMapper;

    @Inject
    protected RefreshTokenRepositoryJdbc refreshTokenRepository;

    @Inject
    protected UserRepository userRepository;

    @Inject
    protected UserRoleRepositoryJdbc userRoleRepository;

    @Inject
    protected RoleRepositoryJdbc roleRepository;

    @Inject
    protected UserCredentialsRepository userCredentialRepository;

    @Inject
    protected InboxRepository inboxRepository;

    @Inject
    protected SessionRepositoryJdbc sessionRepository;

    @Inject
    protected RolePermissionRepositoryJdbc rolePermissionRepository;

    @Inject
    protected LoginAttemptRepository loginAttemptRepository;

    @Inject
    protected PermissionRepository permissionRepository;

    @Inject
    protected ObjectMapper mapper;

    @Inject
    protected MockMailbox mailbox;

    @Inject
    protected ISendEmailsUseCase sendEmails;

    @Inject
    protected OAuthClientRepository oauthClients;

    @Inject
    protected ClientSecretIssuer clientSecrets;

    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * A request that anybody could make.
     */
    protected static RequestSpecification request() {
        return given().contentType(ContentType.JSON).header("Idempotency-Key", UUID.randomUUID());
    }

    protected static RequestSpecification as(TokenResponse user) {
        return as(user.token());
    }

    protected static RequestSpecification as(String token) {
        return request().header("Authorization", "Bearer " + token);
    }

    /**
     * An application that is in the database, and a secret of it.
     */
    protected record Application(OAuthClientEntity client, String secret) {
    }

    protected Application register(OAuthClientEntity.OAuthClientEntityBuilder<?, ?> client) {
        OAuthClientEntity registered = oauthClients.insert(client.build());
        return QuarkusTransaction.requiringNew().call(() ->
                new Application(registered, clientSecrets.issue(registered.getId(), null).clientSecret()));
    }

    /**
     * @return a token with which the application acts for itself
     */
    protected static String tokenOf(Application application, String... scopes) {
        return given().auth().preemptive().basic(application.client().getClientId(), application.secret())
                .formParam("grant_type", "client_credentials")
                .formParam("scope", String.join(" ", scopes))
                .when().post("/oauth2/token").then().statusCode(200)
                .extract().path("access_token");
    }

    protected RolePermissionDTO createRolePermissionHTTP(
            TokenResponse master,
            PermissionDTO permissionHTTP,
            RoleDTO roleHTTTP
    ) {

        String url = "/v1/role-permission";

        CreateRolePermissionDTO dto = new CreateRolePermissionDTO(
                roleHTTTP.getId(),
                permissionHTTP.getId(),
                PermissionEffectEnum.ALLOW,
                "{\"scope\": \"all\"}",
                null
        );

        RolePermissionDTO result = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + master.token())
                .body(dto)
                .when()
                .post(url)
                .then()
                .statusCode(201)
                .extract()
                .jsonPath()
                .getObject("data", RolePermissionDTO.class);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isNotNull();
        assertThat(result.getAssignedBy()).isEqualTo(master.user().getId());
        assertThat(result.getPermissionId()).isEqualTo(permissionHTTP.getId());
        assertThat(result.getRoleId()).isEqualTo(roleHTTTP.getId());

        return result;
    }

    protected TokenResponse loginMasterHTTP() {
        final String url = "/v1/auth";

        LoginUserDTO dto = new LoginUserDTO(
                "admin@janus.local",
                "MasterPassword123!"
        );

        TokenResponse result = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID())
                .body(dto)
                .when()
                .post(url + "/login")
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getObject("data", LoginResponse.class).tokens();

        assertThat(result.user().getId()).isNotNull();
        assertThat(result.user().getEmail()).isEqualTo(dto.email());

        assertThat(result.token()).isNotBlank();
        assertThat(result.refreshToken()).isNotBlank();

        assertThat(result.expToken()).isInTheFuture();
        assertThat(result.expRefreshToken()).isInTheFuture();

        return result;
    }

    protected RoleDTO createRoleHTTTP(TokenResponse masterToken) {
        var key = generateRandomString();
        final String url = "/v1/role";

        CreateRoleDTO dto = new CreateRoleDTO(
                "role name " + key,
                "desc " + key,
                "role-name-" + key.toLowerCase()
        );

        RoleDTO result = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + masterToken.token())
                .body(dto)
                .when()
                .post(url)
                .then()
                .statusCode(201)
                .extract()
                .jsonPath()
                .getObject("data", RoleDTO.class);

        assertThat(result.getId()).isNotNull();
        assertThat(result.getName()).isEqualTo(dto.name());
        assertThat(result.getSlug()).isEqualTo(dto.slug());
        assertThat(result.getDescription()).isEqualTo(dto.description());

        return result;
    }

    protected TokenResponse createUserHTTP() {
        String chars = generateRandomString().toLowerCase();
        final String url = "/v1/auth";

        CreateUserDTO dto = new CreateUserDTO(
                "user" + chars + "@gmail.com",
                "username" + chars,
                "fullname" + chars,
                PASSWORD
        );

        TokenResponse result = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID())
                .body(dto)
                .when()
                .post(url + "/register")
                .then()
                .statusCode(201)
                .extract()
                .jsonPath()
                .getObject("data", LoginResponse.class).tokens();

        assertThat(result.user().getId()).isNotNull();
        assertThat(result.user().getUsername()).isEqualTo(dto.getUsername());
        assertThat(result.user().getEmail()).isEqualTo(dto.getEmail());

        assertThat(result.token()).isNotBlank();
        assertThat(result.refreshToken()).isNotBlank();

        assertThat(result.expToken()).isInTheFuture();
        assertThat(result.expRefreshToken()).isInTheFuture();

        return result;
    }

    protected String generateRandomString(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            int index = RANDOM.nextInt(CHARACTERS.length());
            sb.append(CHARACTERS.charAt(index));
        }
        return sb.toString();
    }

    protected String generateRandomString() {
        return generateRandomString(15);
    }

    protected RolePermissionEntity createSampleRolePermissionEntity(UUID roleId, UUID permissionId, UUID assignedBy) {
        return RolePermissionEntity.builder()
                .roleId(roleId)
                .permissionId(permissionId)
                .effect(PermissionEffectEnum.ALLOW)
                .conditions("{\"scope\": \"all\"}")
                .expiresAt(OffsetDateTime.now().plusDays(30))
                .assignedBy(assignedBy)
                .assignedAt(OffsetDateTime.now())
                .build();
    }

    protected RolePermissionEntity createRolePermissionEntity(UUID roleId, UUID permissionId, UUID assignedBy) {
        return createSampleRolePermissionEntity(roleId, permissionId, assignedBy);
    }

    protected PermissionEntity createSamplePermissionEntity(UUID createdBy) {
        var chars = generateRandomString().toLowerCase();

        return PermissionEntity.builder()
                .name("Read Users " + chars)
                .slug("users:read:" + chars)
                .description("Permission to read user data")
                .module("IDENTITY")
                .resource("USER")
                .action("read-" + chars)
                .riskLevel(PermissionRiskLevel.LOW)
                .isActive(true)
                .isSystem(false)
                .metadata("{\"category\": \"user_management\"}")
                .createdBy(createdBy)
                .build();
    }

    protected PermissionEntity createPermissionEntity(UUID createdBy) {
        return createSamplePermissionEntity(createdBy);
    }

    protected PermissionEntity initPermission(UUID createdBy) {
        return permissionRepository.insert(createSamplePermissionEntity(createdBy));
    }

    protected PermissionDTO createPermissionHTTP(TokenResponse masterToken) {
        final String url = "/v1/permission";
        String key = generateRandomString().toLowerCase();
        String idempotencyKey = UUID.randomUUID().toString();

        CreatePermissionDTO dto = new CreatePermissionDTO(
                "name-" + key,
                "slug-" + key,
                "Permission used by tests",
                "IDENTITY",
                "USER",
                "action-" + key,
                PermissionRiskLevel.LOW,
                true,
                null
        );

        PermissionDTO result = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", idempotencyKey)
                .header("Authorization", "Bearer " + masterToken.token())
                .body(dto)
                .when()
                .post(url)
                .then()
                .statusCode(201)
                .extract()
                .jsonPath()
                .getObject("data", PermissionDTO.class);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isNotNull();
        assertThat(result.getName()).isEqualTo(dto.name());
        assertThat(result.getSlug()).isEqualTo(dto.slug());
        assertThat(result.getDescription()).isEqualTo(dto.description());
        assertThat(result.getModule()).isEqualTo(dto.module());
        assertThat(result.getResource()).isEqualTo(dto.resource());
        assertThat(result.getAction()).isEqualTo(dto.action());
        assertThat(result.getRiskLevel()).isEqualTo(dto.riskLevel());
        assertThat(result.getIsActive()).isEqualTo(dto.isActive());
        assertThat(result.getIsSystem()).isFalse();

        return result;
    }

    protected SessionEntity createSampleSession(UUID userId) {
        OffsetDateTime now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        SessionEntity entity = new SessionEntity();
        entity.setUserId(userId);
        entity.setIpAddress("192.168.1.1");
        entity.setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
        entity.setIsRevoked(false);
        entity.setExpiresAt(now.plusHours(24));
        entity.setLastUsedAt(now);
        entity.setAuthentication(new Authentication(now, Set.of(AuthenticationMethod.PASSWORD)));
        return entity;
    }

    protected SessionEntity initSession(UUID userId) {
        return sessionRepository.insert(createSampleSession(userId));
    }

    /**
     * What a user has to give the second factor.
     */
    protected record Authenticator(TotpSecret secret, List<String> recoveryCodes) {
    }

    /**
     * The code of now is used here: the next one that works is the one of 30 seconds from now.
     */
    protected Authenticator addAuthenticatorHTTP(TokenResponse user) {
        TotpSecret secret = new TotpSecret(postAs(user, "/v1/mfa/authenticator", Map.of()).path("data.secret"));
        List<String> recoveryCodes = postAs(user, "/v1/mfa/authenticator/confirm",
                Map.of("code", secret.codeAt(Instant.now()))).path("data.recoveryCodes");
        return new Authenticator(secret, recoveryCodes);
    }

    /**
     * The device recognizes the user, so it logs in alone.
     */
    protected SoftwareAuthenticator addPasskeyHTTP(TokenResponse user) {
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator("http://localhost:3000");
        Map<String, Object> options = postAs(user, "/v1/passkey/options", Map.of()).path("data");
        postAs(user, "/v1/passkey", Map.of("name", "phone", "credential", authenticator.create(options)));
        return authenticator;
    }

    private static ExtractableResponse<Response> postAs(TokenResponse user, String path, Object body) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + user.token())
                .header("Idempotency-Key", UUID.randomUUID())
                .body(body)
                .when().post(path)
                .then().statusCode(oneOf(200, 201)).extract();
    }

    /**
     * @return an address that no other test uses, because what goes wrong from one address adds up
     */
    protected static String anyAddress() {
        return "10.%d.%d.%d".formatted(RANDOM.nextInt(256), RANDOM.nextInt(256), RANDOM.nextInt(256));
    }

    /**
     * Sends the e-mails that wait, until the one with this subject arrives.
     */
    protected Mail lastMailTo(String address, String subject) {
        return await().atMost(Duration.ofSeconds(10)).until(() -> {
            sendEmails.execute();
            return mailbox.getMailsSentTo(address).stream()
                    .filter(mail -> mail.getSubject().equals(subject))
                    .reduce((earlier, later) -> later);
        }, Optional::isPresent).orElseThrow();
    }

    /**
     * @return what the link of the e-mail gives to the page
     */
    protected static String tokenIn(Mail mail) {
        Matcher link = Pattern.compile("[?&]token=([\\w-]+)").matcher(mail.getText());
        assertThat(link.find()).isTrue();
        return link.group(1);
    }

    /**
     * Makes the only session of the user look older, which is what sensitive changes do not accept.
     */
    protected void loggedInAnHourAgo(TokenResponse user) {
        OffsetDateTime now = OffsetDateTime.now();
        SessionEntity session = sessionRepository
                .findActiveByUserId(user.user().getId(), now, now.minusDays(1)).getFirst();
        session.setAuthentication(
                new Authentication(now.minusHours(1), Set.of(AuthenticationMethod.PASSWORD)));
        sessionRepository.save(session);
    }

    protected RefreshTokenEntity createSampleRefreshToken(UUID sessionId, UUID userId, String tokenHash) {
        RefreshTokenEntity entity = new RefreshTokenEntity();
        entity.setSessionId(sessionId);
        entity.setUserId(userId);
        entity.setTokenHash(tokenHash);
        entity.setExpiresAt(OffsetDateTime.now().plusDays(1));
        return entity;
    }

    protected RefreshTokenEntity initRefreshToken(UUID sessionId, UUID userId, String tokenHash) {
        return refreshTokenRepository.insert(createSampleRefreshToken(sessionId, userId, tokenHash));
    }

    protected UserRoleDTO createUserRoleHTTP(
            TokenResponse master,
            TokenResponse usr,
            RoleDTO role
    ) {
        UUID key = UUID.randomUUID();
        String url = "/v1/user-role";

        CreateUserRoleDTO dto = new CreateUserRoleDTO(usr.user().getId(), role.getId(), null);

        UserRoleDTO object = given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + master.token())
                .header("Idempotency-Key", key.toString())
                .body(dto)
                .when()
                .post(url)
                .then()
                .statusCode(201)
                .body("success", equalTo(true))
                .extract()
                .jsonPath()
                .getObject("data", UserRoleDTO.class);

        assertThat(object.getId()).isNotNull();
        assertThat(object.getRoleId()).isEqualTo(role.getId());
        assertThat(object.getUserId()).isEqualTo(usr.user().getId());

        return object;
    }

    protected UserRoleEntity initUserRole(UUID userId, UUID roleId, OffsetDateTime expiresAt) {
        UserRoleEntity userRole = new UserRoleEntity();
        userRole.setId(UUID.randomUUID());
        userRole.setUserId(userId);
        userRole.setRoleId(roleId);
        userRole.setExpiresAt(expiresAt);
        userRole.setAssignedById(userId);

        return userRoleRepository.insert(userRole);
    }

    /**
     * Creates a user who has these permissions.
     */
    protected TokenResponse createOperatorHTTP(String... permissions) {
        TokenResponse operator = createUserHTTP();
        initUserRole(operator.user().getId(), initRoleWith(permissions).getId(), null);
        return operator;
    }

    protected RoleEntity initRoleWith(String... permissions) {
        RoleEntity role = initRole();
        for (String slug : permissions) {
            initGrant(role, slug);
        }
        return role;
    }

    protected RolePermissionEntity initGrant(RoleEntity role, String permission) {
        return rolePermissionRepository.insert(RolePermissionEntity.builder()
                .roleId(role.getId())
                .permissionId(permissionId(permission))
                .build());
    }

    protected UUID permissionId(String slug) {
        return permissionRepository.findAll().stream()
                .filter(permission -> permission.getSlug().equals(slug))
                .findFirst().orElseThrow().getId();
    }

    protected InboxEntity createSampleInbox() {
        InboxEntity inbox = new InboxEntity();
        inbox.setId(UUID.randomUUID());
        inbox.setMessageKey("msg-" + UUID.randomUUID());
        inbox.setConsumerGroup("order-processing-group");
        inbox.setStatus(InboxStatusEnum.PROCESSING);
        inbox.setResponsePayload("{\"status\":\"success\"}");
        inbox.setResponseCode(200);
        return inbox;
    }

    protected InboxEntity initInbox() {
        InboxEntity inbox = createSampleInbox();
        return inboxRepository.insert(inbox);
    }

    protected UserCredentialsEntity createSampleCredentials(UUID userId) {
        UserCredentialsEntity credentials = new UserCredentialsEntity();
        credentials.setId(UUID.randomUUID());
        credentials.setUserId(userId);
        credentials.setPasswordHash("$argon2id$v=19$m=65536,t=3,p=4$somehashvalue");
        return credentials;
    }

    protected UserCredentialsEntity initCredentials() {
        UserEntity user = initUser();
        UserCredentialsEntity credentials = createSampleCredentials(user.getId());
        return userCredentialRepository.insert(credentials);
    }


    protected UserEntity initUser() {
        UserEntity user = createSampleUser();
        return userRepository.insert(user);
    }

    protected UserEntity createSampleUser() {
        return UserEntity.builder()
                .id(UUID.randomUUID())
                .email("test.user-" + UUID.randomUUID() + "@janus.org")
                .username("testuser_" + System.currentTimeMillis() + UUID.randomUUID())
                .fullName("Test User")
                .isActive(true)
                .isEmailVerified(true)
                .version(0L)
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();
    }

    protected RoleEntity createSampleRole(String name, String slug) {
        RoleEntity role = new RoleEntity();
        role.setId(UUID.randomUUID());
        role.setName(name);
        role.setSlug(slug + UUID.randomUUID());
        role.setDescription("Description of role " + name);
        role.setIsActive(true);
        role.setIsSystem(false);
        return role;
    }

    protected RoleEntity initRole() {
        var key = UUID.randomUUID().toString();
        RoleEntity role = createSampleRole("role name" + key, "role-name-" + key);
        return roleRepository.insert(role);
    }

    protected RoleEntity createSampleRole(String name, String slug, boolean isActive) {
        RoleEntity role = new RoleEntity();
        role.setId(UUID.randomUUID());
        role.setName(name);
        role.setSlug(slug + UUID.randomUUID());
        role.setDescription("Description of role " + name);
        role.setIsActive(isActive);
        role.setIsSystem(false);
        return role;
    }

    protected RoleEntity initRole(boolean isActive) {
        var key = UUID.randomUUID().toString();
        RoleEntity role = createSampleRole("role name" + key, "role-name-" + key, isActive);
        return roleRepository.insert(role);
    }

    protected RoleEntity initRole(String name, String slug) {
        RoleEntity role = createSampleRole(name, slug);
        return roleRepository.insert(role);
    }

}
