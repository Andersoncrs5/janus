package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.event.Event;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.event.SecondFactorEnabled;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.event.DomainEvent;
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

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    SecondFactorActivation activation;

    @Test
    @DisplayName("enables the factor, gives the recovery codes and tells the others")
    void enables() {
        MfaFactorEntity factor = MfaFactorEntity.builder().userId(UUID.randomUUID()).build();
        when(recoveryCodes.renew(factor.getUserId())).thenReturn(List.of("a", "b"));

        assertThat(activation.enable(factor)).containsExactly("a", "b");

        InOrder order = inOrder(factors, recoveryCodes, events);
        order.verify(factors).save(factor);
        order.verify(recoveryCodes).renew(factor.getUserId());
        order.verify(events).fire(new SecondFactorEnabled(factor.getUserId()));
        assertThat(factor.getEnabledAt()).isEqualTo(OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC));
    }
}
