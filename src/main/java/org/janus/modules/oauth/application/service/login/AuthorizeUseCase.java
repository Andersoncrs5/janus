package org.janus.modules.oauth.application.service.login;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.IFindAuthenticationMethodsUseCase;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome.Step;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.application.dto.login.ShownConsent;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.event.ApplicationAllowed;
import org.janus.modules.oauth.domain.event.ApplicationOpened;
import org.janus.modules.oauth.domain.login.AuthorizationCode;
import org.janus.modules.oauth.domain.login.CodeChallenge;
import org.janus.modules.oauth.domain.login.Prompt;
import org.janus.modules.oauth.domain.login.ResponseMode;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.modules.oauth.port.in.login.IAuthorizeUseCase;
import org.janus.modules.oauth.port.out.AuthorizationCodeRepository;
import org.janus.modules.oauth.port.out.ConsentRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;

@ApplicationScoped
@RequiredArgsConstructor
public class AuthorizeUseCase implements IAuthorizeUseCase {

    private static final Duration CODE_LIFETIME = Duration.ofMinutes(1);

    private final AuthorizationRequestPolicy policy;
    private final FreshLoginPolicy freshLogin;
    private final AuthorizationCodeRepository codes;
    private final ConsentRepository consents;
    private final IResolveSessionAccessUseCase resolveAccess;
    private final IFindActivePermissionsUseCase findPermissions;
    private final IFindAuthenticationMethodsUseCase findMethods;
    private final IRegisterUseCase register;
    private final TokenProperties properties;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    @Transactional
    public AuthorizationOutcome execute(AuthorizationRequest request, @Nullable OpenedSession opened) {
        return withClient(request, client -> enter(client, request, opened, request.asks(Prompt.CONSENT)));
    }

    @Override
    @Transactional
    public AuthorizationOutcome allow(AuthorizationRequest request, OpenedSession opened, ShownConsent consent) {
        return withClient(request, client -> {
            UUID user = opened.user().getId();
            if (user.equals(consent.userId())) {
                Set<String> allowed = new HashSet<>(request.scopes());
                allowed.retainAll(consent.scopes());
                consents.add(user, client.getId(), allowed);
                events.fire(new ApplicationAllowed(user, client.getClientId(), allowed));
            }
            return enter(client, request, opened, false);
        });
    }

    @Override
    public AuthorizationOutcome deny(AuthorizationRequest request) {
        return withClient(request, client ->
                refuse(request, OAuthError.ACCESS_DENIED.because("The user did not allow it")));
    }

    private AuthorizationOutcome withClient(
            AuthorizationRequest request, Function<OAuthClientEntity, AuthorizationOutcome> next) {
        Result<OAuthClientEntity> client = policy.clientOf(request);
        if (client.isFailure()) {
            return new AuthorizationOutcome.Stopped(client.getError());
        }
        Result<?> valid = policy.check(client.getData(), request);
        return valid.isSuccess() ? next.apply(client.getData()) : refuse(request, valid);
    }

    /**
     * @param asksAlways whether the user has to allow it even if they did it before
     */
    private AuthorizationOutcome enter(
            OAuthClientEntity client,
            AuthorizationRequest request,
            @Nullable OpenedSession opened,
            boolean asksAlways
    ) {
        if (request.asks(Prompt.CREATE) && register.isOpen()) {
            return need(Step.REGISTER, request);
        }
        if (opened == null) {
            return need(Step.LOG_IN, request);
        }
        if (request.asks(Prompt.SELECT_ACCOUNT)) {
            return need(Step.CHOOSE_ACCOUNT, request);
        }
        if (request.needsTwoFactors() && !opened.session().getAuthentication().isMultiFactor()) {
            return AuthenticationMethod.areMultiFactor(findMethods.execute(opened.user().getId()))
                    ? need(Step.USE_TWO_FACTORS, request)
                    : refuse(request, OAuthError.UNMET_AUTHENTICATION_REQUIREMENTS.because(
                            "The user has no second factor"));
        }
        if (!freshLogin.isFresh(request, opened.session())) {
            return need(Step.CONFIRM_LOGIN, request);
        }
        Set<String> scopes = scopesOf(request, opened);
        if (scopes.isEmpty()) {
            return refuse(request, OAuthError.ACCESS_DENIED.because("The user has none of these permissions"));
        }
        UserEntity user = opened.user();
        if (asksAlways || !client.getIsTrusted()
                && !consents.scopesOf(user.getId(), client.getId()).containsAll(scopes)) {
            return request.asks(Prompt.NONE)
                    ? refuse(request, OAuthError.CONSENT_REQUIRED.because("The user has to allow it first"))
                    : new AuthorizationOutcome.ConsentNeeded(
                            client, user, request.redirectUri(), scopes,
                            findPermissions.find(OidcScope.permissionsIn(scopes)));
        }
        String code = SecretTokens.generate();
        codes.insert(SecretTokens.hash(code), AuthorizationCode.builder()
                .id(UUID.randomUUID())
                .clientId(client.getId())
                .sessionId(opened.session().getId())
                .redirectUri(request.redirectUri())
                .scopes(scopes)
                .resource(request.resource())
                .nonce(request.nonce())
                .challenge(Optional.ofNullable(request.codeChallenge()).map(CodeChallenge::new).orElse(null))
                .expiresAt(OffsetDateTime.now(clock).plus(CODE_LIFETIME))
                .build());
        events.fire(new ApplicationOpened(user.getId(), client.getClientId(), opened.session().getId(), scopes));
        return answer(request, Map.of("code", code));
    }

    private AuthorizationOutcome need(Step step, AuthorizationRequest request) {
        return request.asks(Prompt.NONE)
                ? refuse(request, OAuthError.LOGIN_REQUIRED.because("The user has to log in first"))
                : new AuthorizationOutcome.UserNeeded(step, freshLogin.mark(request));
    }

    /**
     * An application never gets a permission that the user does not have, whatever the user allows.
     */
    private Set<String> scopesOf(AuthorizationRequest request, OpenedSession opened) {
        Set<String> scopes = new HashSet<>(request.scopes());
        Set<String> permissions = OidcScope.permissionsIn(scopes);
        if (!permissions.isEmpty()) {
            permissions.removeAll(resolveAccess
                    .execute(opened.user().getId(), opened.session().getAuthentication()).access().permissions());
            scopes.removeAll(permissions);
        }
        return scopes;
    }

    private AuthorizationOutcome refuse(AuthorizationRequest request, Result<?> failure) {
        return answer(request, Map.of("error", failure.getCode(), "error_description", failure.getError()));
    }

    /**
     * The issuer lets an application that has other login providers know which one answers (RFC 9207).
     */
    private AuthorizationOutcome answer(AuthorizationRequest request, Map<String, String> content) {
        Map<String, String> parameters = new TreeMap<>(content);
        parameters.put("iss", properties.issuer());
        if (request.state() != null) {
            parameters.put("state", request.state());
        }
        ResponseMode mode = ResponseMode.find(request.responseMode(), request.redirectUri()).orElse(ResponseMode.QUERY);
        return new AuthorizationOutcome.Answered(mode, request.redirectUri(), parameters);
    }
}
