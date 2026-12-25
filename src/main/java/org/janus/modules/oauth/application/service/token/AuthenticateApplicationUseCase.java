package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ITokenSigner;
import org.janus.modules.oauth.port.in.token.IAuthenticateApplicationUseCase;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.util.Map;
import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class AuthenticateApplicationUseCase implements IAuthenticateApplicationUseCase {

    private final ITokenSigner tokenSigner;
    private final ActiveApplications applications;
    private final TokenProperties properties;

    @Override
    public Optional<Caller> execute(String token) {
        return tokenSigner.verify(TokenType.ACCESS, properties.audience(), token)
                .filter(AuthenticateApplicationUseCase::isOfApplication)
                .flatMap(claims -> applications.find(claims).map(application -> Caller.builder()
                        .type(Caller.Type.APPLICATION)
                        .credentialId(application.secretId())
                        .applicationId(application.client().getId())
                        .permissions(application.scopes())
                        .expiresAt(TokenClaims.expirationOf(claims))
                        .build()));
    }

    /**
     * An application may also have the token of a user, whose subject is the user.
     */
    private static boolean isOfApplication(Map<String, Object> claims) {
        return claims.get(TokenClaims.SUBJECT).equals(claims.get(TokenClaims.CLIENT_ID));
    }
}
