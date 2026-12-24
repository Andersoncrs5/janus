package org.janus.modules.oauth.application.service.client;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.oauth.domain.client.ClientRules;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.util.List;
import java.util.Set;

/**
 * Whether an application may be like the operator wants. An application may do what its scopes say, whoever created it, so
 * operators only deal with the ones that can do no more than them.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ClientSettingsPolicy {

    private final IFindActivePermissionsUseCase findPermissions;
    private final TokenProperties properties;

    /**
     * Whether there may be an application like this one, and the operator may decide it.
     */
    public Result<Void> check(OAuthClientEntity client, Caller operator) {
        List<FieldError> problems = ClientRules.problemsOf(client, properties.audience());
        Set<String> unknown = OidcScope.permissionsIn(client.getScopes());
        unknown.removeAll(findPermissions.execute(Set.copyOf(unknown)));
        if (!unknown.isEmpty()) {
            problems.add(new FieldError("scopes", "must be permissions, or the scopes of OpenID Connect. Nobody knows: "
                    + String.join(", ", unknown)));
        }
        return problems.isEmpty()
                ? checkOperator(client, operator)
                : Result.invalid("The request has invalid fields", problems);
    }

    /**
     * Whether the operator may do something to the application.
     */
    public Result<Void> checkOperator(OAuthClientEntity client, Caller operator) {
        if (operator.hasRole(SystemRoles.MASTER)) {
            return Result.ok();
        }
        Set<String> missing = OidcScope.permissionsIn(client.getScopes());
        missing.removeAll(operator.permissions());
        return missing.isEmpty() ? Result.ok() : Result.forbidden(
                "You cannot do this to an application that can do more than you: " + String.join(", ", missing));
    }
}
