package org.janus.modules.social.adapter.out.provider;

import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.profile.SocialProfile;

import java.util.Map;

import static org.janus.modules.social.adapter.out.provider.Answers.isTrue;
import static org.janus.modules.social.adapter.out.provider.Answers.text;

@RequiredArgsConstructor
final class DiscordAccounts implements Accounts {

    static final String ID = "discord";

    private final String api;
    private final ProviderHttp http;

    @Override
    public SocialProfile of(String token) {
        Map<String, Object> user = http.ask(ID, ProviderHttp.get(api + "/users/@me", token));
        String name = text(user, "global_name");
        return new SocialProfile(ID, text(user, "id"), text(user, "email"), isTrue(user, "verified"),
                name == null ? text(user, "username") : name);
    }
}
