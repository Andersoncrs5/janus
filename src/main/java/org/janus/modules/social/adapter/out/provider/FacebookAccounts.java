package org.janus.modules.social.adapter.out.provider;

import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.profile.SocialProfile;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.janus.modules.social.adapter.out.provider.Answers.text;

/**
 * The people of Facebook. It does not say whether it checked the e-mail, so nobody may believe it.
 */
@RequiredArgsConstructor
final class FacebookAccounts implements Accounts {

    static final String ID = "facebook";

    private final String api;
    private final String appSecret;
    private final ProviderHttp http;

    @Override
    public SocialProfile of(String token) {
        URI page = ProviderHttp.address(api + "/me", Map.of(
                "fields", "id,name,email",
                "appsecret_proof", proof(token)));
        Map<String, Object> user = http.ask(ID, ProviderHttp.get(page.toString(), token));
        return new SocialProfile(ID, text(user, "id"), text(user, "email"), false, text(user, "name"));
    }

    /**
     * With it nobody else can use a stolen token when the application at Facebook has "Require App Secret" on.
     */
    private String proof(String token) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(token.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Every Java platform has HmacSHA256", e);
        }
    }
}
