package org.janus.modules.social.adapter.out.provider;

import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.domain.visit.ProviderRequest;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.net.URI;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.janus.modules.social.adapter.out.provider.Answers.text;

/**
 * Apple says the name of the person only at the first login, and through the browser. The rest comes signed.
 */
@RequiredArgsConstructor
public class AppleProvider implements SocialProvider {

    private final OidcProvider openId;
    private final JsonCodec json;

    @Override
    public String id() {
        return openId.id();
    }

    @Override
    public String name() {
        return openId.name();
    }

    @Override
    public URI loginAddress(ProviderRequest request) {
        return openId.loginAddress(request);
    }

    @Override
    public SocialProfile profileOf(ProviderAnswer answer, ProviderRequest request) {
        SocialProfile profile = openId.profileOf(answer, request);
        return new SocialProfile(
                profile.provider(), profile.subject(), profile.email(), profile.emailVerified(), nameIn(answer.user()));
    }

    @Nullable
    private String nameIn(@Nullable String user) {
        return json.tryRead(user, Map.class)
                .map(about -> about.get("name"))
                .filter(Map.class::isInstance)
                .map(name -> joined((Map<String, ?>) name))
                .orElse(null);
    }

    private static String joined(Map<String, ?> name) {
        return Stream.of("firstName", "lastName")
                .map(part -> text(name, part)).filter(Objects::nonNull).collect(Collectors.joining(" "));
    }
}
