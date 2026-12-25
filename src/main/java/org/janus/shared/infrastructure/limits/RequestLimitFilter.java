package org.janus.shared.infrastructure.limits;

import io.smallrye.mutiny.Uni;
import jakarta.annotation.Nullable;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RequestCaller;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Asks who sends too much to wait, and tells all others what they have left, in the headers of the draft
 * draft-ietf-httpapi-ratelimit-headers.
 */
@RequiredArgsConstructor
public class RequestLimitFilter {

    private static final String USAGES = "janus.rate-limits";

    private final RequestLimits limits;
    private final CurrentClient client;
    private final RequestCaller requestCaller;

    /**
     * Before anything else, so that it costs nothing to refuse a request.
     */
    @ServerRequestFilter(preMatching = true)
    public Uni<Response> countRequest(ContainerRequestContext request) {
        return check(request, limits.request(client.info()));
    }

    @StrictlyLimited
    @ServerRequestFilter(priority = Priorities.AUTHENTICATION - 1)
    public Uni<Response> countSignIn(ContainerRequestContext request) {
        return check(request, limits.signIn(client.info()));
    }

    /**
     * After the credentials, which say who it is.
     */
    @ServerRequestFilter(priority = Priorities.AUTHORIZATION + 1)
    public Uni<Response> countCall(ContainerRequestContext request) {
        return check(request, Optional.ofNullable(requestCaller.getCaller()).flatMap(limits::call));
    }

    /**
     * Goes on at once when the count is there, and otherwise lets the thread do something else until it is.
     *
     * @return what to answer now, {@code null} to go on
     */
    private static @Nullable Uni<Response> check(
            ContainerRequestContext request, Optional<CompletionStage<RequestUsage>> count) {
        if (count.isEmpty()) {
            return null;
        }
        CompletableFuture<RequestUsage> usage = count.get().toCompletableFuture();
        if (!usage.isDone()) {
            return Uni.createFrom().completionStage(usage).map(counted -> answerTo(request, counted));
        }
        Response answer = answerTo(request, usage.join());
        return answer == null ? null : Uni.createFrom().item(answer);
    }

    private static @Nullable Response answerTo(ContainerRequestContext request, RequestUsage usage) {
        List<RequestUsage> usages = usagesOf(request);
        usages.add(usage);
        request.setProperty(USAGES, usages);
        return usage.isAllowed() ? null : Responses.problem(Result.tooManyRequests(
                "Too many requests. Try again in a moment", usage.retryIn()));
    }

    @SuppressWarnings("unchecked")
    private static List<RequestUsage> usagesOf(ContainerRequestContext request) {
        List<RequestUsage> usages = (List<RequestUsage>) request.getProperty(USAGES);
        return usages == null ? new ArrayList<>() : usages;
    }

    @ServerResponseFilter
    public void tell(ContainerRequestContext request, ContainerResponseContext response) {
        List<RequestUsage> usages = usagesOf(request);
        if (!usages.isEmpty()) {
            response.getHeaders().putSingle("RateLimit-Policy", describe(usages, usage -> "q=%d;w=%d".formatted(
                    usage.limit().limit(), usage.limit().window().toSeconds())));
            response.getHeaders().putSingle("RateLimit", describe(usages, usage -> "r=%d;t=%d".formatted(
                    usage.remaining(), usage.untilFull().plusSeconds(1).minusNanos(1).toSeconds())));
        }
    }

    private static String describe(List<RequestUsage> usages, Function<RequestUsage, String> numbers) {
        return usages.stream()
                .map(usage -> "\"" + usage.name() + "\";" + numbers.apply(usage))
                .collect(Collectors.joining(", "));
    }
}
