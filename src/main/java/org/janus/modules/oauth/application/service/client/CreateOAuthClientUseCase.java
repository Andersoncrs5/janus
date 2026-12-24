package org.janus.modules.oauth.application.service.client;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.NewOAuthClientDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.oauth.application.mapper.OAuthClientMapper;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.OAuthClientChanged;
import org.janus.modules.oauth.port.in.client.ICreateOAuthClientUseCase;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateOAuthClientUseCase implements ICreateOAuthClientUseCase {

    private static final Map<String, Result<OAuthClientEntity>> ERRORS = Map.of(
            "uk_oauth_clients_client_id", Result.conflict("Another application has, or had, this client id"));

    private static final Pattern UUID_FORM = Pattern.compile("(?i)[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");

    private final OAuthClientRepository repository;
    private final ClientSecretIssuer secrets;
    private final ClientSettingsPolicy policy;
    private final OAuthClientMapper mapper;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<NewOAuthClientDTO> execute(OAuthClientSettingsDTO settings, Caller operator) {
        if (looksLikeUser(settings.clientId())) {
            return Result.invalid("The request has invalid fields",
                    List.of(new FieldError("clientId", "cannot be a UUID, which is what users have")));
        }
        OAuthClientEntity client = mapper.toEntity(settings);
        if (client.getClientId() == null) {
            client.setClientId(UUID.randomUUID().toString());
        }
        return policy.check(client, operator)
                .flatMap(allowed -> guard(() -> Result.created(repository.insert(client)), ERRORS))
                .onSuccess(created -> events.fire(
                        new OAuthClientChanged(created.getId(), created.getClientId(), Change.CREATED)))
                .map(created -> new NewOAuthClientDTO(mapper.toDTO(created),
                        created.isPublic() ? null : secrets.issue(created.getId(), null).clientSecret()));
    }

    /**
     * A token says in the same place who the user is, or the application when it acts for itself. Nobody should be able to
     * choose an application that some API takes for a user (RFC 9700, section 4.15).
     */
    private static boolean looksLikeUser(@Nullable String clientId) {
        return clientId != null && UUID_FORM.matcher(clientId).matches();
    }
}
