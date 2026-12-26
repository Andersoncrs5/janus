package org.janus.modules.oauth.application.dto.client;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.annotation.Nullable;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * @param clientSecret the whole secret, which nobody sees again after this. A public application has none
 */
@Schema(description = "An application that was just registered")
public record NewOAuthClientDTO(@JsonUnwrapped OAuthClientDTO client, @Nullable String clientSecret) {

    @Override
    public String toString() {
        return "NewOAuthClientDTO[client=" + client + "]";
    }
}
