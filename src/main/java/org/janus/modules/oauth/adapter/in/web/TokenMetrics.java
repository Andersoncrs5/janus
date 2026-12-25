package org.janus.modules.oauth.adapter.in.web;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.result.Result;

/**
 * Counts the tokens that applications get, and why they do not get others.
 */
@ApplicationScoped
@RequiredArgsConstructor
class TokenMetrics {

    private static final String UNKNOWN = "unknown";

    private final MeterRegistry meters;

    /**
     * @param grantType what the application wrote. Only the names that Janus knows become labels, because anybody can
     *                  invent others
     */
    void count(@Nullable String grantType, Result<?> answer) {
        String grant = EnumValue.find(GrantType.class, grantType).map(GrantType::getValue).orElse(UNKNOWN);
        String outcome = answer.isSuccess() ? "given" : answer.getCode();
        meters.counter("janus.oauth.tokens", "grant", grant, "outcome", outcome).increment();
    }
}
