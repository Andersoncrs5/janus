package org.janus.modules.mfa.application.service.factor;

import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.totp.TotpSecret;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.throttle.Backoff;
import org.janus.shared.domain.throttle.Throttle;
import org.janus.shared.infrastructure.properties.MfaProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthenticatorCodes")
class AuthenticatorCodesTest {

    private static final Backoff POLICY =
            new Backoff(5, Duration.ofSeconds(30), Duration.ofMinutes(15), Duration.ofDays(1));
    private static final TotpSecret SECRET = TotpSecret.generate();
    private static final long STEP = TestClock.START.getEpochSecond() / 30;

    private final MfaFactorEntity factor =
            MfaFactorEntity.builder().id(UUID.randomUUID()).userId(UUID.randomUUID()).secret("encrypted").build();
    private final String subject = factor.getUserId().toString();

    @Mock
    MfaFactorRepository factors;

    @Mock
    AuthenticatorSecrets secrets;

    @Mock
    Throttle throttle;

    @Spy
    MfaProperties properties = ConfigMappings.of(MfaProperties.class, Map.of());

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    AuthenticatorCodes codes;

    private void givenFactor() {
        when(throttle.attempt("mfa-code", subject, POLICY)).thenReturn(Optional.empty());
        when(secrets.of(factor)).thenReturn(SECRET);
    }

    @Test
    @DisplayName("accepts the code of now, remembers its step and forgets the mistakes")
    void accepts() {
        givenFactor();
        when(factors.useStep(factor.getId(), STEP)).thenReturn(true);

        assertThat(codes.check(factor, SECRET.codeAt(TestClock.START)).isSuccess()).isTrue();

        assertThat(factor.getLastUsedStep()).isEqualTo(STEP);
        InOrder order = inOrder(throttle, factors);
        order.verify(throttle).attempt("mfa-code", subject, POLICY);
        order.verify(factors).useStep(factor.getId(), STEP);
        order.verify(throttle).clear("mfa-code", subject);
    }

    private void assertRefused(Result<Void> result) {
        assertThat(result)
                .returns(403, Result::getStatus)
                .returns("invalid_code", Result::getCode)
                .returns("The code is wrong or was already used", Result::getError);
        verify(throttle, never()).clear(any(), any());
    }

    @Test
    @DisplayName("refuses a wrong code, which counts as a guess")
    void wrongCode() {
        givenFactor();

        assertRefused(codes.check(factor, SECRET.codeAt(TestClock.START.plusSeconds(3600))));

        verifyNoInteractions(factors);
    }

    @Test
    @DisplayName("refuses a code for the second time")
    void usedCode() {
        givenFactor();
        when(factors.useStep(factor.getId(), STEP)).thenReturn(false);

        assertRefused(codes.check(factor, SECRET.codeAt(TestClock.START)));
    }

    @Test
    @DisplayName("does not look at the code after too many guesses")
    void blocked() {
        when(throttle.attempt("mfa-code", subject, POLICY)).thenReturn(Optional.of(Duration.ofSeconds(30)));

        assertThat(codes.check(factor, SECRET.codeAt(TestClock.START)))
                .returns(429, Result::getStatus)
                .returns("too_many_attempts", Result::getCode)
                .returns(Duration.ofSeconds(30), Result::getRetryAfter);

        verifyNoInteractions(secrets, factors);
    }
}
