package org.janus.modules.mfa.application.service.factor;

import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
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
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SecondFactorActivation")
class SecondFactorActivationTest {

    @Mock
    MfaFactorRepository factors;

    @Mock
    RecoveryCodes recoveryCodes;

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    SecondFactorActivation activation;

    @Test
    @DisplayName("enables the factor and gives the recovery codes")
    void enables() {
        MfaFactorEntity factor = MfaFactorEntity.builder().userId(UUID.randomUUID()).build();
        when(recoveryCodes.renew(factor.getUserId())).thenReturn(List.of("a", "b"));

        assertThat(activation.enable(factor)).containsExactly("a", "b");

        InOrder order = inOrder(factors, recoveryCodes);
        order.verify(factors).save(factor);
        order.verify(recoveryCodes).renew(factor.getUserId());
        assertThat(factor.getEnabledAt()).isEqualTo(OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC));
    }
}
