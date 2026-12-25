package org.janus.modules.social.adapter.out.provider;

import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.modules.social.domain.profile.SocialProfile;

import java.util.Map;

import static org.janus.modules.social.adapter.out.provider.Answers.text;

@RequiredArgsConstructor
final class XAccounts implements Accounts {

    static final String ID = "x";

    private final String api;
    private final ProviderHttp http;

    @Override
    public SocialProfile of(String token) {
        Map<String, Object> answer =
                http.ask(ID, ProviderHttp.get(api + "/2/users/me?user.fields=confirmed_email", token));
        if (!(answer.get("data") instanceof Map<?, ?> data)) {
            throw new ProviderException(ProviderException.Kind.REFUSED, "There is no person in the answer", null);
        }
        Map<String, ?> user = (Map<String, ?>) data;
        return new SocialProfile(ID, text(user, "id"), text(user, "confirmed_email"), true, text(user, "name"));
    }
}
