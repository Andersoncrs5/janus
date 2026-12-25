package org.janus.modules.oauth.application.dto.client;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * @param clientSecret the whole secret, which nobody sees again after this
 */
@Schema(description = "A secret that was just created")
public record NewClientSecretDTO(@JsonUnwrapped ClientSecretDTO details, String clientSecret) {

    @Override
    public String toString() {
        return "NewClientSecretDTO[details=" + details + "]";
    }
}
