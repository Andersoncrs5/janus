package org.janus.modules.activity.adapter.in.web;

import io.vertx.ext.web.RoutingContext;
import jakarta.annotation.Nullable;
import org.janus.shared.domain.client.Actor;

/**
 * What only the endpoints know about a request.
 *
 * @param route the path as the API describes it, {@code null} when there is no such endpoint
 */
record RequestDetails(@Nullable String route, Actor actor) {

    private static final String KEY = "janus.request-details";

    void keepIn(RoutingContext request) {
        request.put(KEY, this);
    }

    @Nullable
    static RequestDetails of(RoutingContext request) {
        return request.get(KEY);
    }
}
