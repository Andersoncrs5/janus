package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.event.Event;
import org.janus.modules.mfa.domain.event.RecoveryCodeUsed;
import org.janus.modules.mfa.domain.recovery.RecoveryCode;
import org.janus.modules.mfa.port.out.RecoveryCodeRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.properties.MfaProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RecoveryCodes")
class RecoveryCodesTest {

    private static final UUID USER = UUID.randomUUID();
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);

    @Mock
    RecoveryCodeRepository repository;

    @Spy
    MfaProperties properties = ConfigMappings.of(MfaProperties.class, Map.of());

    @Spy
    Clock clock = new TestClock();

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    RecoveryCodes codes;

    @Captor
    ArgumentCaptor<List<String>> hashes;

    @Test
    @DisplayName("gives ten codes, of which it only keeps the hashes, in the place of the old ones")
    void renews() {
        List<String> given = codes.renew(USER);

        InOrder order = inOrder(repository);
        order.verify(repository).deleteByUserId(USER);
        order.verify(repository).insertAll(eq(USER), hashes.capture());
        assertThat(given).hasSize(10).doesNotHaveDuplicates();
        assertThat(hashes.getValue())
                .containsExactlyElementsOf(given.stream().map(code -> RecoveryCode.of(code).hash()).toList());
    }

    @Test
    @DisplayName("accepts a code only if the repository says that it was not used, and then tells the others")
    void uses() {
        RecoveryCode code = RecoveryCode.generate();
        when(repository.use(USER, code.hash(), NOW)).thenReturn(true, false);

        assertThat(codes.use(USER, code.text())).isTrue();
        verify(events).fire(new RecoveryCodeUsed(USER));

        assertThat(codes.use(USER, code.text())).isFalse();
        verifyNoMoreInteractions(events);
    }
}
