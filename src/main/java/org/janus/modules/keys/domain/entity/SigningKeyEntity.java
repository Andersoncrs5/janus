package org.janus.modules.keys.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

import java.time.OffsetDateTime;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SigningKeyEntity extends BaseEntity {

    /**
     * Identifies the key in the header of the tokens: the thumbprint of the public key (RFC 7638).
     */
    private String kid;

    private String algorithm;

    /**
     * SubjectPublicKeyInfo in base64.
     */
    private String publicKey;

    /**
     * PKCS#8 in base64, encrypted.
     */
    private String privateKey;

    /**
     * When it starts to sign.
     */
    private OffsetDateTime activeFrom;

    /**
     * Until when it verifies tokens. Unknown while no other key took its place.
     */
    private OffsetDateTime expiresAt;

    private OffsetDateTime revokedAt;
}
