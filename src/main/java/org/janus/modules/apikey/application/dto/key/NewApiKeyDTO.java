package org.janus.modules.apikey.application.dto.key;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * @param key the whole key, which nobody sees again after this
 */
@Schema(description = "A key that was just created")
public record NewApiKeyDTO(String key, @JsonUnwrapped ApiKeyDTO details) {

    @Override
    public String toString() {
        return "NewApiKeyDTO[details=" + details + "]";
    }
}
