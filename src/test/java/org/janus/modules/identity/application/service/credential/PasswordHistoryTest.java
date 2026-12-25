package org.janus.modules.identity.application.service.credential;

import org.janus.modules.identity.port.out.PasswordHistoryRepository;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.infrastructure.properties.PasswordProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("PasswordHistory")
class PasswordHistoryTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    PasswordHistoryRepository repository;

    @Mock
    PasswordEncoderPort passwordEncoder;

    private PasswordHistory history;

    @BeforeEach
    void setUp() {
        history = historyOf(3);
    }

    private PasswordHistory historyOf(int size) {
        return new PasswordHistory(repository, passwordEncoder, ConfigMappings.of(PasswordProperties.class,
                Map.of("janus.security.password.history", String.valueOf(size))));
    }

    @Test
    @DisplayName("refuses any of the last passwords")
    void repeated() {
        when(repository.findLast(USER, 3)).thenReturn(List.of("newest", "older", "oldest"));
        when(passwordEncoder.matches("password", "newest")).thenReturn(false);
        when(passwordEncoder.matches("password", "older")).thenReturn(true);

        assertThat(history.check(USER, "password"))
                .returns(400, Result::getStatus)
                .returns("repeated_password", Result::getCode)
                .returns(List.of(new FieldError("password", "must not be one of your last passwords")),
                        Result::getFieldErrors);
        verify(passwordEncoder, never()).matches("password", "oldest");
    }

    @Test
    @DisplayName("accepts another password")
    void another() {
        when(repository.findLast(USER, 3)).thenReturn(List.of("newest", "older"));

        assertThat(history.check(USER, "password").isSuccess()).isTrue();
        verify(passwordEncoder, times(2)).matches(eq("password"), any());
    }

    @Test
    @DisplayName("keeps no more passwords than it compares")
    void adds() {
        history.add(USER, "hash");

        InOrder order = inOrder(repository);
        order.verify(repository).insert(USER, "hash");
        order.verify(repository).deleteAllButLast(USER, 3);
    }

    @Test
    @DisplayName("keeps nothing when it is turned off")
    void turnedOff() {
        historyOf(0).add(USER, "hash");

        verify(repository, never()).insert(any(), any());
        verify(repository).deleteAllButLast(USER, 0);
    }
}
