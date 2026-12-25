package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.event.Event;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.event.SecondFactorEnabled;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.support.TestClock;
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
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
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

    private final MfaFactorEntity factor = factorOf(3L);

    private static MfaFactorEntity factorOf(long version) {
        return MfaFactorEntity.builder().id(new UUID(0, 1)).userId(new UUID(0, 2)).version(version).build();
    }

    @Test
    @DisplayName("locks and enables the factor, gives the recovery codes and tells the others")
    void enables() {
        when(factors.findByIdForUpdate(factor.getId())).thenReturn(Optional.of(factor));
        when(recoveryCodes.renew(factor.getUserId())).thenReturn(List.of("a", "b"));

        assertThat(activation.enable(factor)).containsExactly("a", "b");

        InOrder order = inOrder(factors, recoveryCodes, events);
        order.verify(factors).findByIdForUpdate(factor.getId());
        order.verify(factors).save(factor);
        order.verify(recoveryCodes).renew(factor.getUserId());
        order.verify(events).fire(new SecondFactorEnabled(factor.getUserId()));
        assertThat(factor.getEnabledAt()).isEqualTo(OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("enables nothing when the secret changed since the code was right")
    void changedMeanwhile() {
        when(factors.findByIdForUpdate(factor.getId())).thenReturn(Optional.of(factorOf(4)));

        assertThatThrownBy(() -> activation.enable(factor)).isInstanceOf(OptimisticLockException.class);

        verify(factors, never()).save(any());
        verifyNoInteractions(recoveryCodes, events);
    }

    @Test
    @DisplayName("enables nothing when somebody removed the factor since the code was right")
    void removedMeanwhile() {
        when(factors.findByIdForUpdate(factor.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> activation.enable(factor)).isInstanceOf(OptimisticLockException.class);

        verifyNoInteractions(recoveryCodes, events);
    }
}
