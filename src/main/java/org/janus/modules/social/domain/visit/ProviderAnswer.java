package org.janus.modules.social.domain.visit;

import jakarta.annotation.Nullable;

/**
 * What somebody brings from a provider. All of it comes through the browser, so it may be anything.
 *
 * @param code  what Janus gets the profile with, {@code null} when there is an error
 * @param error why the provider did not let the person in
 * @param user  the name, in JSON, which Apple tells here and only at the first time
 */
public record ProviderAnswer(
        @Nullable String state, @Nullable String code, @Nullable String error, @Nullable String user) {
}
