package org.janus.modules.reliability.adapter.in.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.idempotency.Idempotency;
import org.janus.modules.reliability.domain.idempotency.IdempotentRequest;
import org.janus.modules.reliability.domain.idempotency.StoredResponse;
import org.janus.modules.reliability.port.in.idempotency.IIdempotentRequestsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Runs each request to an {@link Idempotent} endpoint once, and gives its answer to the repetitions.
 */
@Provider
@Idempotent
@Priority(Priorities.AUTHORIZATION + 1)
@RequiredArgsConstructor
public class IdempotencyFilter implements ContainerRequestFilter, ContainerResponseFilter {

    private static final String KEY_HEADER = "Idempotency-Key";
    private static final String REPLAYED_HEADER = "Idempotency-Replayed";
    private static final String ANONYMOUS = "anonymous";
    private static final String REQUEST = "janus.idempotency.request";
    private static final String RESERVATION = "janus.idempotency.reservation";

    private final IIdempotentRequestsUseCase idempotentRequests;
    private final ObjectMapper json;

    @Override
    public void filter(ContainerRequestContext context) throws IOException {
        List<String> keys = context.getHeaders().getOrDefault(KEY_HEADER, List.of());
        if (keys.isEmpty()) {
            context.abortWith(Responses.problem(400, "The Idempotency-Key header is required"));
            return;
        }
        UUID key = keys.size() == 1 ? parse(keys.getFirst()) : null;
        if (key == null) {
            context.abortWith(Responses.problem(400, "The Idempotency-Key must be one UUID"));
            return;
        }
        IdempotentRequest request = new IdempotentRequest(callerOf(context), key, fingerprintOf(context));
        Result<Idempotency> result = idempotentRequests.begin(request);
        if (result.isFailure()) {
            context.abortWith(Responses.of(result, null));
            return;
        }
        switch (result.getData()) {
            case Idempotency.First first -> {
                context.setProperty(REQUEST, request);
                context.setProperty(RESERVATION, first.reservation());
            }
            case Idempotency.Repeated repeated -> context.abortWith(Response.status(repeated.response().status())
                    .type(repeated.response().contentType())
                    .entity(repeated.response().body())
                    .header(REPLAYED_HEADER, true)
                    .build());
        }
    }

    @Override
    public void filter(ContainerRequestContext context, ContainerResponseContext response) throws IOException {
        UUID reservation = (UUID) context.getProperty(RESERVATION);
        if (reservation == null) {
            return;
        }
        if (response.getStatusInfo().getFamily() != Response.Status.Family.SUCCESSFUL) {
            idempotentRequests.abandon(reservation);
            return;
        }
        String body = response.hasEntity() ? json.writeValueAsString(response.getEntity()) : null;
        idempotentRequests.complete((IdempotentRequest) context.getProperty(REQUEST), reservation,
                new StoredResponse(response.getStatus(), MediaType.APPLICATION_JSON, body));
    }

    private static UUID parse(String key) {
        try {
            return UUID.fromString(key);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String callerOf(ContainerRequestContext context) {
        Caller caller = (Caller) context.getProperty(CurrentUser.CALLER);
        return caller == null ? ANONYMOUS : caller.userId().toString();
    }

    private static String fingerprintOf(ContainerRequestContext context) throws IOException {
        byte[] body = context.getEntityStream().readAllBytes();
        context.setEntityStream(new ByteArrayInputStream(body));
        return SecretTokens.hash(context.getMethod() + " " + context.getUriInfo().getRequestUri().getRawPath()
                + "\n" + new String(body, StandardCharsets.UTF_8));
    }
}
