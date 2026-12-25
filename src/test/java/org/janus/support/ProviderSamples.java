package org.janus.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.janus.modules.social.adapter.out.provider.OidcProvider;
import org.janus.modules.social.adapter.out.provider.OidcSettings;
import org.janus.modules.social.adapter.out.provider.ProviderHttp;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.time.Clock;

/**
 * Providers that ask the fake one.
 */
public final class ProviderSamples {

    private ProviderSamples() {
    }

    public static OidcSettings.OidcSettingsBuilder settings(FakeIdentityProvider fake) {
        return OidcSettings.builder()
                .id("fake").name("Fake")
                .issuer(fake.issuer())
                .clientId(FakeIdentityProvider.CLIENT_ID)
                .clientSecret(() -> FakeIdentityProvider.CLIENT_SECRET);
    }

    public static OidcProvider provider(OidcSettings settings, Clock clock) {
        return new OidcProvider(settings, new ProviderHttp(FakeSite.http(), new JsonCodec(new ObjectMapper())), clock);
    }
}
