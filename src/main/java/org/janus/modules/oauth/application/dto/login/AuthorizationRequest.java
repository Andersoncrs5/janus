package org.janus.modules.oauth.application.dto.login;

import jakarta.annotation.Nullable;
import lombok.Builder;
import org.janus.modules.oauth.domain.login.Prompt;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.security.AssuranceLevel;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * What an application asks for when it sends a user to log in, as the browser brought it (OpenID Connect Core 1.0,
 * section 3.1.2.1). Nothing here can be trusted yet.
 *
 * @param prompts    what the user should do
 * @param maxAge     how many seconds ago the user may have logged in
 * @param acrValues  how the user should log in, any of them
 * @param loginSince the mark that Janus gave to the browser before a new login
 * @param repeated   a parameter that is there more than once
 * @param request    a token with all the parameters
 * @param requestUri where such a token is
 */
@Builder
public record AuthorizationRequest(
        @Nullable String clientId,
        @Nullable String redirectUri,
        @Nullable String responseType,
        @Nullable String responseMode,
        Set<String> scopes,
        @Nullable String state,
        @Nullable String nonce,
        @Nullable String codeChallenge,
        @Nullable String codeChallengeMethod,
        @Nullable String resource,
        Set<String> prompts,
        @Nullable String maxAge,
        @Nullable String idTokenHint,
        Set<String> acrValues,
        @Nullable String loginSince,
        @Nullable String repeated,
        @Nullable String request,
        @Nullable String requestUri
) {

    public boolean asks(Prompt prompt) {
        return prompts.contains(prompt.getValue());
    }

    /**
     * An application only wishes for a level, so one that nobody here knows does not count.
     *
     * @return whether two factors are the least that the application takes
     */
    public boolean needsTwoFactors() {
        return acrValues.stream()
                .flatMap(value -> EnumValue.find(AssuranceLevel.class, value).stream())
                .collect(Collectors.toSet())
                .equals(Set.of(AssuranceLevel.TWO_FACTORS));
    }
}
