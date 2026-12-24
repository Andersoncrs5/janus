package org.janus.shared.domain.client;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.security.Caller;

/**
 * Who and what is behind something that happens now.
 *
 * @param caller  who makes the request, {@code null} when nobody is authenticated
 * @param client  where the request comes from, {@code null} when there is no request, as in a job
 * @param traceId finds it in the logs and in the traces
 */
public record Provenance(@Nullable Caller caller, @Nullable ClientInfo client, @Nullable String traceId) {
}
