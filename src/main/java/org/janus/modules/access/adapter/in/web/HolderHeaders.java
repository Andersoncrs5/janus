package org.janus.modules.access.adapter.in.web;

import jakarta.ws.rs.core.Response;
import org.janus.shared.domain.security.Caller;

import java.util.TreeSet;

/**
 * Tells a gateway who makes the request, so that it tells the application behind it.
 */
final class HolderHeaders {

    private static final String PREFIX = "X-Janus-";

    private HolderHeaders() {
    }

    static Response with(Caller holder) {
        return Response.noContent()
                .header(PREFIX + "Subject", holder.id())
                .header(PREFIX + "Subject-Type", holder.type())
                .header(PREFIX + "Application", holder.applicationId())
                .header(PREFIX + "Operator", holder.operatorId())
                .header(PREFIX + "Roles", String.join(",", new TreeSet<>(holder.roles())))
                .build();
    }
}
