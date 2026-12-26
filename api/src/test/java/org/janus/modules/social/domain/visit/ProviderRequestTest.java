package org.janus.modules.social.domain.visit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("ProviderRequest")
class ProviderRequestTest {

    @Test
    @DisplayName("shows the provider the challenge of RFC 7636 and not the secret behind it")
    void challenge() {
        ProviderRequest request = new ProviderRequest(
                "state", "nonce", "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk", "https://id.example.org/callback");

        assertThat(request.codeChallenge()).isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");
    }
}
