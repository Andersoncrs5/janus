package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.util.Set;

/**
 * Decides who the access tokens of an application are for. An API has to refuse the ones for another, so nobody who
 * gets a token can use it somewhere else.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AudiencePolicy {

    private final TokenProperties properties;

    /**
     * @param resource who the application asks for, {@code null} when it does not say
     */
    public Result<String> audienceOf(OAuthClientEntity client, @Nullable String resource) {
        if (resource != null) {
            return client.getAudiences().contains(resource)
                    ? Result.ok(resource)
                    : OAuthError.INVALID_TARGET.because("The application may not have tokens for this resource");
        }
        return Result.ok(client.getAudiences().stream().findFirst().orElse(properties.issuer()));
    }

    /**
     * @param granted who the application asked for when the user logged in, {@code null} when it did not say
     */
    public Result<String> audienceOf(OAuthClientEntity client, @Nullable String granted, @Nullable String resource) {
        return granted == null || resource == null || granted.equals(resource)
                ? audienceOf(client, resource == null ? granted : resource)
                : OAuthError.INVALID_TARGET.because("The user logged in for another resource");
    }

    /**
     * @param audiences who a token of the application is for
     * @return whether the application may still have such a token. Janus itself is there for everybody
     */
    public boolean allows(OAuthClientEntity client, Set<String> audiences) {
        return audiences.stream().allMatch(audience ->
                audience.equals(properties.issuer()) || client.getAudiences().contains(audience));
    }
}
