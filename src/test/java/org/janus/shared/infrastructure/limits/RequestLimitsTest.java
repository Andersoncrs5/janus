package org.janus.shared.infrastructure.limits;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.RequestLimitProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.janus.shared.domain.security.Caller.Type.API_KEY;
import static org.janus.shared.domain.security.Caller.Type.SESSION;

@Tag("unit")
@DisplayName("RequestLimits")
class RequestLimitsTest {

    private static final ClientInfo CLIENT = new ClientInfo("203.0.113.7", null);

    private final MeterRegistry meters = new SimpleMeterRegistry();

    private RequestLimits limits(Map<String, String> settings) {
        Map<String, String> all = new HashMap<>(Map.of(
                "janus.rate-limits.address.limit", "3",
                "janus.rate-limits.sign-in.limit", "2",
                "janus.rate-limits.caller.limit", "1"));
        all.putAll(settings);
        RequestLimitProperties properties = ConfigMappings.of(RequestLimitProperties.class, all);
        MemoryCounts memory = new MemoryCounts(new TestClock());
        return new RequestLimits(properties, new RequestCounter(memory, (RedisCounts) null, properties, meters), meters);
    }

    private static Optional<RequestUsage> usageOf(Optional<CompletionStage<RequestUsage>> count) {
        return count.map(usage -> usage.toCompletableFuture().join());
    }

    private static Caller caller(Caller.Type type, UUID userId) {
        return Caller.builder().type(type).credentialId(UUID.randomUUID()).userId(userId)
                .roles(Set.of()).permissions(Set.of()).build();
    }

    @Test
    @DisplayName("counts the requests of an address, and its attempts to get in apart from them")
    void kinds() {
        RequestLimits limits = limits(Map.of());

        assertThat(usageOf(limits.request(CLIENT))).hasValueSatisfying(usage -> assertThat(usage)
                .returns("address", RequestUsage::name)
                .returns(3, counted -> counted.limit().limit())
                .returns(2, RequestUsage::remaining));
        assertThat(usageOf(limits.signIn(CLIENT))).hasValueSatisfying(usage -> assertThat(usage)
                .returns("sign-in", RequestUsage::name)
                .returns(1, RequestUsage::remaining));
    }

    @Test
    @DisplayName("takes a whole IPv6 network for one client, because it may change its address at will")
    void sameNetwork() {
        RequestLimits limits = limits(Map.of());

        limits.request(new ClientInfo("2001:db8:1:2::1", null));

        assertThat(usageOf(limits.request(new ClientInfo("2001:db8:1:2:ffff::9", null))).map(RequestUsage::remaining))
                .hasValue(1);
        assertThat(usageOf(limits.request(new ClientInfo("2001:db8:1:3::1", null))).map(RequestUsage::remaining)).hasValue(2);
    }

    @Test
    @DisplayName("counts what a user does with all sessions together, and each API key alone")
    void callers() {
        RequestLimits limits = limits(Map.of());
        UUID user = UUID.randomUUID();

        assertThat(usageOf(limits.call(caller(SESSION, user)))).get().returns(true, RequestUsage::isAllowed);
        assertThat(usageOf(limits.call(caller(SESSION, user)))).get().returns(false, RequestUsage::isAllowed);
        assertThat(usageOf(limits.call(caller(API_KEY, user)))).get().returns(true, RequestUsage::isAllowed);
        assertThat(usageOf(limits.call(caller(API_KEY, user)))).get().returns(true, RequestUsage::isAllowed);
    }

    @Test
    @DisplayName("tells the operators how many it does not let through")
    void metric() {
        RequestLimits limits = limits(Map.of());

        for (int i = 0; i < 5; i++) {
            limits.request(CLIENT);
        }

        assertThat(meters.counter("janus.throttled", "action", "address").count()).isEqualTo(2);
    }

    @Test
    @DisplayName("does not count the addresses that the operators trust, but does count who calls from there")
    void exempt() {
        RequestLimits limits = limits(Map.of("janus.rate-limits.exempt", "203.0.113.0/24,2001:db8::1"));

        assertThat(limits.request(CLIENT)).isEmpty();
        assertThat(limits.signIn(new ClientInfo("2001:db8::1", null))).isEmpty();
        assertThat(limits.request(new ClientInfo("198.51.100.1", null))).isPresent();
        assertThat(limits.call(caller(SESSION, UUID.randomUUID()))).isPresent();
    }

    @Test
    @DisplayName("counts nothing when somebody else does it, such as a gateway")
    void off() {
        RequestLimits limits = limits(Map.of("janus.rate-limits.enabled", "false"));

        assertThat(limits.request(CLIENT)).isEmpty();
        assertThat(limits.signIn(CLIENT)).isEmpty();
        assertThat(limits.call(caller(SESSION, UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("does not start with an address that is none")
    void wrongAddress() {
        Map<String, String> settings = Map.of("janus.rate-limits.exempt", "gateway.internal");

        assertThatIllegalArgumentException().isThrownBy(() -> limits(settings))
                .withMessage("gateway.internal in janus.rate-limits.exempt is no address and no network");
    }
}
