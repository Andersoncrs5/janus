package org.janus.modules.oauth.application.service.login;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.domain.login.Prompt;
import org.janus.shared.domain.security.SignaturePort;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Knows whether the last login of the user is enough for an application, which may want a recent one or a new one.
 * <p>
 * After a new login the browser comes back with the same request, and with a mark that says since when a login counts.
 * Without it Janus would ask for the login again and again. Only Janus can write a mark, and it is worth nothing in
 * another request, so nobody can use one to do without the login.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class FreshLoginPolicy {

    private static final String PURPOSE = "oauth-login";
    private static final Duration MARK_LIFETIME = Duration.ofHours(1);

    private final SignaturePort signatures;
    private final Clock clock;

    public boolean isFresh(AuthorizationRequest request, SessionEntity session) {
        return isRecent(request, session.getAuthentication().at().toInstant()) || isFor(request, session);
    }

    /**
     * @return whether the user logged in because of this request
     */
    public boolean isFor(AuthorizationRequest request, SessionEntity session) {
        Instant loggedInAt = session.getAuthentication().at().toInstant();
        return markedSince(request).filter(since -> !loggedInAt.isBefore(since)).isPresent();
    }

    private boolean isRecent(AuthorizationRequest request, Instant loggedInAt) {
        return !request.asks(Prompt.LOGIN) && (request.maxAge() == null
                || !loggedInAt.plusSeconds(Long.parseLong(request.maxAge())).isBefore(clock.instant()));
    }

    /**
     * @return the mark for a login that happens from now on, or nothing when any login will do
     */
    @Nullable
    public String mark(AuthorizationRequest request) {
        if (!request.asks(Prompt.LOGIN) && request.maxAge() == null && request.idTokenHint() == null) {
            return null;
        }
        String since = String.valueOf(clock.millis());
        return since + "." + signatures.sign(textOf(request, since), PURPOSE);
    }

    private Optional<Instant> markedSince(AuthorizationRequest request) {
        String[] parts = Objects.requireNonNullElse(request.loginSince(), "").split("\\.", 2);
        return parts.length == 2 && signatures.isRight(parts[1], textOf(request, parts[0]), PURPOSE)
                ? Optional.of(Instant.ofEpochMilli(Long.parseLong(parts[0])))
                        .filter(since -> !since.plus(MARK_LIFETIME).isBefore(clock.instant()))
                : Optional.empty();
    }

    private static String textOf(AuthorizationRequest request, String since) {
        return Stream.of(since, request.clientId(), request.state(), request.nonce(), request.codeChallenge())
                .map(String::valueOf)
                .collect(Collectors.joining("\n"));
    }
}
