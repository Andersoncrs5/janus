package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.oauth.application.dto.token.IssuedToken;
import org.janus.modules.oauth.port.in.token.IFindTokenHolderUseCase;
import org.janus.shared.domain.security.Caller;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class FindTokenHolderUseCase implements IFindTokenHolderUseCase {

    private final TokenReader tokens;
    private final ActiveGrants grants;
    private final ActiveApplications applications;
    private final AudiencePolicy audiences;

    @Override
    public Optional<Caller> execute(String token, String audience) {
        return tokens.read(token).flatMap(issued -> switch (issued) {
            case IssuedToken.OfUser(UUID grantId, Map<String, Object> claims) when isFor(audience, claims) ->
                    userBehind(grantId, claims);
            case IssuedToken.OfApplication(Map<String, Object> claims) when isFor(audience, claims) ->
                    applications.find(claims).map(application -> application.toCaller(claims));
            default -> Optional.empty();
        });
    }

    private static boolean isFor(String audience, Map<String, Object> claims) {
        return TokenClaims.audiencesOf(claims).contains(audience);
    }

    private Optional<Caller> userBehind(UUID grantId, Map<String, Object> claims) {
        return grants.find(grantId)
                .filter(active -> audiences.allows(active.client(), TokenClaims.audiencesOf(claims)))
                .map(active -> active.toCaller(claims));
    }
}
