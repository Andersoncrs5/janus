package org.janus.modules.oauth.application.service.logout;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.oauth.application.dto.logout.LogoutOutcome;
import org.janus.modules.oauth.application.dto.logout.LogoutRequest;
import org.janus.modules.oauth.application.dto.token.IdTokenHint;
import org.janus.modules.oauth.application.service.token.IdTokenHints;
import org.janus.modules.oauth.domain.client.ClientUris;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.in.logout.ILogOutUseCase;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;
import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class LogOutUseCase implements ILogOutUseCase {

    private final IdTokenHints hints;
    private final OAuthClientRepository clients;
    private final IManageSessionsUseCase sessions;

    /**
     * What a request says. Nothing that it asks for counts when a part of it is wrong.
     */
    private record Origin(
            @Nullable IdTokenHint hint,
            @Nullable OAuthClientEntity client,
            @Nullable String goesTo,
            @Nullable String problem
    ) {

        static Origin wrong(String problem) {
            return new Origin(null, null, null, problem);
        }
    }

    @Override
    @ResultTransaction
    public LogoutOutcome execute(LogoutRequest request, @Nullable OpenedSession opened) {
        Origin origin = originOf(request);
        if (opened != null && !isOf(opened, origin.hint())) {
            return new LogoutOutcome.ConfirmationNeeded(
                    opened.user(), origin.client(), origin.goesTo(), origin.problem());
        }
        return end(origin, opened);
    }

    @Override
    @ResultTransaction
    public LogoutOutcome confirm(LogoutRequest request, @Nullable OpenedSession opened) {
        return end(originOf(request), opened);
    }

    private static boolean isOf(OpenedSession opened, @Nullable IdTokenHint hint) {
        return hint != null && opened.session().getId().equals(hint.sessionId());
    }

    private LogoutOutcome end(Origin origin, @Nullable OpenedSession opened) {
        IdTokenHint hint = origin.hint();
        if (hint != null && hint.sessionId() != null) {
            sessions.end(hint.userId(), hint.sessionId());
        }
        if (opened != null && !isOf(opened, hint)) {
            sessions.end(opened.user().getId(), opened.session().getId());
        }
        return new LogoutOutcome.LoggedOut(origin.goesTo());
    }

    private Origin originOf(LogoutRequest request) {
        if (request.repeated() != null) {
            return Origin.wrong(request.repeated() + " is there more than once");
        }
        IdTokenHint hint = null;
        if (request.idTokenHint() != null) {
            hint = hints.read(request.idTokenHint()).orElse(null);
            if (hint == null) {
                return Origin.wrong("id_token_hint is not an ID token of Janus");
            }
            if (request.clientId() != null && !request.clientId().equals(hint.clientId())) {
                return Origin.wrong("client_id is not the application that got id_token_hint");
            }
        }
        return originOf(request, hint, hint == null ? request.clientId() : hint.clientId());
    }

    private Origin originOf(LogoutRequest request, @Nullable IdTokenHint hint, @Nullable String clientId) {
        OAuthClientEntity client = Optional.ofNullable(clientId)
                .flatMap(clients::findByClientId)
                .filter(OAuthClientEntity::getIsActive)
                .orElse(null);
        if (clientId != null && client == null) {
            return Origin.wrong("client_id is not an application that Janus knows");
        }
        String uri = request.redirectUri();
        if (uri == null) {
            return new Origin(hint, client, null, null);
        }
        if (client == null) {
            return Origin.wrong("post_logout_redirect_uri needs id_token_hint or client_id");
        }
        if (!client.getPostLogoutRedirectUris().contains(uri)) {
            return Origin.wrong("post_logout_redirect_uri is not registered for the application");
        }
        Map<String, String> parameters = request.state() == null ? Map.of() : Map.of("state", request.state());
        return new Origin(hint, client, ClientUris.withQuery(uri, parameters), null);
    }
}
