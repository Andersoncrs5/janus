package org.janus.modules.activity.adapter.in.web;

import io.quarkus.vertx.http.runtime.filters.Filters;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.modules.activity.port.in.request.IRecordRequestUseCase;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.shared.infrastructure.web.CurrentClient;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Writes down every request, also the ones that no endpoint sees because the server refuses them before.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class RequestRecorder {

    private static final int FIRST = Integer.MAX_VALUE;
    private static final Actor NOBODY = new Actor(Actor.Type.ANONYMOUS, null, null);

    private final IRecordRequestUseCase recordRequest;
    private final Clock clock;

    void register(@Observes Filters filters) {
        filters.register(this::watch, FIRST);
    }

    private void watch(RoutingContext context) {
        OffsetDateTime occurredAt = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
        long start = System.nanoTime();
        String traceId = RequestTrace.idOf(RequestTrace.current());
        context.addEndHandler(end -> {
            RequestDetails details = RequestDetails.of(context);
            recordRequest.execute(RequestRecord.builder()
                    .occurredAt(occurredAt)
                    .method(context.request().method().name())
                    .route(details == null ? null : details.route())
                    .path(context.request().path())
                    .status(end.succeeded() ? context.response().getStatusCode() : RequestRecord.GONE)
                    .millis((int) Duration.ofNanos(System.nanoTime() - start).toMillis())
                    .actor(details == null ? NOBODY : details.actor())
                    .client(CurrentClient.infoOf(context.request()))
                    .traceId(traceId)
                    .build());
        });
        context.next();
    }
}
