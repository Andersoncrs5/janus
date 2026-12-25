package org.janus.shared.infrastructure.limits;

import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Network;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.shared.infrastructure.properties.RequestLimitProperties;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Keeps one client from taking the time of all the others. It does not wait for the first request to say that a setting
 * is wrong.
 */
@Startup
@ApplicationScoped
public class RequestLimits {

    private static final String EXEMPT = "janus.rate-limits.exempt";

    private final RequestLimitProperties properties;
    private final RequestCounter counter;
    private final MeterRegistry meters;
    private final List<Network> exempt;

    public RequestLimits(RequestLimitProperties properties, RequestCounter counter, MeterRegistry meters) {
        this.properties = properties;
        this.counter = counter;
        this.meters = meters;
        this.exempt = properties.exempt().orElse(List.of()).stream().map(RequestLimits::networkOf).toList();
    }

    private static Network networkOf(String text) {
        return Network.parse(text.strip()).orElseThrow(() -> new IllegalArgumentException(
                text + " in " + EXEMPT + " is no address and no network"));
    }

    /**
     * @return nothing when nobody counts the request
     */
    public Optional<CompletionStage<RequestUsage>> request(ClientInfo client) {
        return isExempt(client) ? Optional.empty() : count("address", client.network(), properties.address());
    }

    public Optional<CompletionStage<RequestUsage>> signIn(ClientInfo client) {
        return isExempt(client) ? Optional.empty() : count("sign-in", client.network(), properties.signIn());
    }

    /**
     * An API key counts alone, so that a program that does too much does not lock its owner out.
     */
    public Optional<CompletionStage<RequestUsage>> call(Caller caller) {
        UUID who = caller.type() == Caller.Type.API_KEY ? caller.credentialId() : caller.id();
        return count("caller", who.toString(), properties.caller());
    }

    private boolean isExempt(ClientInfo client) {
        return exempt.stream().anyMatch(network -> network.contains(client.ipAddress()));
    }

    private Optional<CompletionStage<RequestUsage>> count(String name, String who, RequestLimitProperties.PerMinute limit) {
        if (!properties.enabled()) {
            return Optional.empty();
        }
        return Optional.of(counter.count(name, who, new RateLimit(limit.limit(), limit.window())).thenApply(usage -> {
            if (!usage.isAllowed()) {
                meters.counter("janus.throttled", "action", name).increment();
            }
            return usage;
        }));
    }
}
