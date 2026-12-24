package org.janus.modules.keys.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.key.SigningKey;
import org.janus.modules.keys.port.in.key.IFindPublicKeysUseCase;
import org.jose4j.jwk.JsonWebKey;
import org.jose4j.jwk.Use;
import org.jose4j.lang.JoseException;

import java.util.List;
import java.util.Map;

@ApplicationScoped
@RequiredArgsConstructor
public class FindPublicKeysUseCase implements IFindPublicKeysUseCase {

    private final KeyRing keyRing;

    @Override
    public List<Map<String, Object>> execute() {
        return keyRing.published().stream().map(FindPublicKeysUseCase::toJwk).toList();
    }

    private static Map<String, Object> toJwk(SigningKey key) {
        try {
            JsonWebKey jwk = JsonWebKey.Factory.newJwk(key.publicKey());
            jwk.setKeyId(key.kid());
            jwk.setUse(Use.SIGNATURE);
            jwk.setAlgorithm(SigningKeyCodec.ALGORITHM);
            return jwk.toParams(JsonWebKey.OutputControlLevel.PUBLIC_ONLY);
        } catch (JoseException e) {
            throw new IllegalStateException("The key " + key.kid() + " cannot be published", e);
        }
    }
}
