package org.janus.modules.oauth.application.dto.client;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * @param clientSecret the whole secret, which nobody sees again after this
 */
public record NewClientSecretDTO(@JsonUnwrapped ClientSecretDTO details, String clientSecret) {

    @Override
    public String toString() {
        return "NewClientSecretDTO[details=" + details + "]";
    }
}
