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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SecondFactorCodes")
class SecondFactorCodesTest {

    private static final Backoff POLICY =
            new Backoff(5, Duration.ofSeconds(30), Duration.ofMinutes(15), Duration.ofDays(1));
    private static final TotpSecret SECRET = TotpSecret.generate();
    private static final long STEP = TestClock.START.getEpochSecond() / 30;
    private static final String RECOVERY_CODE = "ABCD-EFGH-2345-67QR";

    private final MfaFactorEntity factor =
            MfaFactorEntity.builder().id(UUID.randomUUID()).userId(UUID.randomUUID()).secret("encrypted").build();
    private final String subject = factor.getUserId().toString();

    @Mock
    MfaFactorRepository factors;

    @Mock
    AuthenticatorSecrets secrets;

    @Mock
    RecoveryCodes recoveryCodes;

    @Mock
    Throttle throttle;

    @Spy
    MfaProperties properties = ConfigMappings.of(MfaProperties.class, Map.of());

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    SecondFactorCodes codes;

    @BeforeEach
    void setUp() {
        lenient().when(throttle.attempt("mfa-code", subject, POLICY)).thenReturn(Optional.empty());
        lenient().when(secrets.of(factor)).thenReturn(SECRET);
    }

    @Test
    @DisplayName("accepts the code of now, remembers its step and forgets the mistakes")
    void acceptsCode() {
        when(factors.useStep(factor.getId(), STEP)).thenReturn(true);

        assertThat(codes.check(factor, SECRET.codeAt(TestClock.START)).isSuccess()).isTrue();

        assertThat(factor.getLastUsedStep()).isEqualTo(STEP);
        InOrder order = inOrder(throttle, factors);
        order.verify(throttle).attempt("mfa-code", subject, POLICY);
        order.verify(factors).useStep(factor.getId(), STEP);
        order.verify(throttle).clear("mfa-code", subject);
        verifyNoInteractions(recoveryCodes);
    }

    @Test
    @DisplayName("accepts a recovery code in the place of the app")
    void acceptsRecoveryCode() {
        when(recoveryCodes.use(factor.getUserId(), RECOVERY_CODE)).thenReturn(true);

        assertThat(codes.check(factor, RECOVERY_CODE).isSuccess()).isTrue();

        InOrder order = inOrder(throttle, recoveryCodes);
        order.verify(throttle).attempt("mfa-code", subject, POLICY);
        order.verify(recoveryCodes).use(factor.getUserId(), RECOVERY_CODE);
        order.verify(throttle).clear("mfa-code", subject);
        verifyNoInteractions(factors);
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
        assertRefused(codes.check(factor, SECRET.codeAt(TestClock.START.plusSeconds(3600))));

        verifyNoInteractions(factors, recoveryCodes);
    }

    @Test
    @DisplayName("refuses a code for the second time")
    void usedCode() {
        when(factors.useStep(factor.getId(), STEP)).thenReturn(false);
        assertRefused(codes.check(factor, SECRET.codeAt(TestClock.START)));

        when(recoveryCodes.use(factor.getUserId(), RECOVERY_CODE)).thenReturn(false);
        assertRefused(codes.check(factor, RECOVERY_CODE));
    }

    @Test
    @DisplayName("does not look at the code after too many guesses")
    void blocked() {
        when(throttle.attempt("mfa-code", subject, POLICY)).thenReturn(Optional.of(Duration.ofSeconds(30)));

        assertThat(codes.check(factor, SECRET.codeAt(TestClock.START)))
                .returns(429, Result::getStatus)
                .returns("too_many_attempts", Result::getCode)
                .returns(Duration.ofSeconds(30), Result::getRetryAfter);

        verifyNoInteractions(secrets, factors, recoveryCodes);
    }
}
