package org.janus.modules.activity.domain.request;

import jakarta.annotation.Nullable;
import lombok.Builder;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;

import java.time.OffsetDateTime;

/**
 * Who asked Janus for what, and what became of it.
 *
 * @param id     {@code null} until it is stored
 * @param route  the path as the API describes it, such as {@code /v1/role/{id}}, {@code null} when it does not exist
 * @param path   what came, without the query, which may have secrets
 * @param status of the answer, {@link #GONE} when nobody waited for it
 */
@Builder
public record RequestRecord(
        @Nullable Long id,
        OffsetDateTime occurredAt,
        String method,
        @Nullable String route,
        String path,
        int status,
        int millis,
        Actor actor,
        @Nullable ClientInfo client,
        @Nullable String traceId
) {

    public static final int GONE = 499;

    private static final int MAX_METHOD = 10;
    private static final int MAX_PATH = 512;

    public RequestRecord {
        method = startOf(method, MAX_METHOD);
        path = startOf(path, MAX_PATH);
    }

    private static String startOf(String text, int length) {
        return text.length() > length ? text.substring(0, length) : text;
    }
}
