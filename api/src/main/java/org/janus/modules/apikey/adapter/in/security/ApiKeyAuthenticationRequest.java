package org.janus.modules.apikey.adapter.in.security;

import io.quarkus.security.identity.request.BaseAuthenticationRequest;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.client.ClientInfo;

/**
 * Asks who a key acts for.
 */
@Getter
@RequiredArgsConstructor
public class ApiKeyAuthenticationRequest extends BaseAuthenticationRequest {

    private final String key;
    private final ClientInfo client;
}
