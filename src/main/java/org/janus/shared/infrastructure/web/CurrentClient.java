package org.janus.shared.infrastructure.web;

import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.net.SocketAddress;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.DeviceMark;
import org.janus.shared.infrastructure.web.page.DeviceCookie;

import java.util.Optional;

/**
 * Tells where the current request comes from. The server has already replaced the address of the connection by the
 * forwarded one, which it only does for the proxies in {@code quarkus.http.proxy.trusted-proxies}.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CurrentClient {

    private static final String TOKEN_HEADER = "X-Device-Token";
    private static final String FINGERPRINT_HEADER = "X-Device-Fingerprint";

    private final CurrentVertxRequest currentRequest;
    private final DeviceCookie cookie;

    /**
     * An application keeps what tells its device apart from others and sends it in a header. For a browser on the own
     * pages a cookie does it.
     */
    public ClientInfo info() {
        HttpServerRequest request = currentRequest.getCurrent().request();
        ClientInfo client = infoOf(request);
        String token = Optional.ofNullable(request.getHeader(TOKEN_HEADER)).or(cookie::token).orElse(null);
        return new ClientInfo(client.ipAddress(), client.userAgent(),
                DeviceMark.of(token, request.getHeader(FINGERPRINT_HEADER)));
    }

    /**
     * @return only where the request comes from, for what does not care about the device
     */
    public static ClientInfo infoOf(HttpServerRequest request) {
        SocketAddress address = request.remoteAddress();
        return new ClientInfo(address == null ? null : address.hostAddress(), request.getHeader(HttpHeaders.USER_AGENT));
    }
}
