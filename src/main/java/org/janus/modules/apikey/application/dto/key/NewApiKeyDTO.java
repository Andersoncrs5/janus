package org.janus.modules.apikey.application.dto.key;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * @param key the whole key, which nobody sees again after this
 */
public record NewApiKeyDTO(String key, @JsonUnwrapped ApiKeyDTO details) {

    @Override
    public String toString() {
        return "NewApiKeyDTO[details=" + details + "]";
    }
}
