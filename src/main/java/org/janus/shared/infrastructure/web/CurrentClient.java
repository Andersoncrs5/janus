package org.janus.shared.infrastructure.web;

import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.net.SocketAddress;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.client.ClientInfo;

/**
 * Tells where the current request comes from. The server has already replaced the address of the connection by the
 * forwarded one, which it only does for the proxies in {@code quarkus.http.proxy.trusted-proxies}.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CurrentClient {

    private final CurrentVertxRequest currentRequest;

    public ClientInfo info() {
        return infoOf(currentRequest.getCurrent().request());
    }

    public static ClientInfo infoOf(HttpServerRequest request) {
        SocketAddress address = request.remoteAddress();
        return new ClientInfo(address == null ? null : address.hostAddress(), request.getHeader(HttpHeaders.USER_AGENT));
    }
}
