package org.janus.modules.oauth.domain.login;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.security.SecretTokens;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * What an application sends at the start of a login, so that only who started it can finish it (PKCE, RFC 7636). It is
 * the hash of a secret that the application shows at the end, together with the code.
 */
public record CodeChallenge(String value) {

    /**
     * The only way to hash it that is accepted. The other one of the standard shows the secret.
     */
    public static final String METHOD = "S256";

    private static final Pattern CHALLENGE = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final Pattern VERIFIER = Pattern.compile("[A-Za-z0-9._~-]{43,128}");

    /**
     * @return nothing when it is not a SHA-256 in base64url
     */
    public static Optional<CodeChallenge> parse(String text) {
        return Optional.of(text).filter(CHALLENGE.asMatchPredicate()).map(CodeChallenge::new);
    }

    public boolean isAnsweredBy(@Nullable String verifier) {
        return verifier != null
                && VERIFIER.matcher(verifier).matches()
                && SecretTokens.hash(verifier).equals(value);
    }
}
