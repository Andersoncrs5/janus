package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.port.in.token.IAuthenticateApplicationUseCase;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.util.Map;
import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class AuthenticateApplicationUseCase implements IAuthenticateApplicationUseCase {

    private final ISignTokensUseCase tokenSigner;
    private final ActiveApplications applications;
    private final TokenProperties properties;

    @Override
    public Optional<Caller> execute(String token) {
        return tokenSigner.verify(TokenType.ACCESS, properties.audience(), token).flatMap(this::callerOf);
    }

    @Override
    public Optional<Caller> recognize(String token) {
        return tokenSigner.recognize(TokenType.ACCESS, token)
                .filter(claims -> TokenClaims.audiencesOf(claims).contains(properties.audience()))
                .flatMap(this::callerOf);
    }

    private Optional<Caller> callerOf(Map<String, Object> claims) {
        return Optional.of(claims)
                .filter(AuthenticateApplicationUseCase::isOfApplication)
                .flatMap(applications::find)
                .map(application -> application.toCaller(claims));
    }

    /**
     * An application may also have the token of a user, whose subject is the user.
     */
    private static boolean isOfApplication(Map<String, Object> claims) {
        return claims.get(TokenClaims.SUBJECT).equals(claims.get(TokenClaims.CLIENT_ID));
    }
}
