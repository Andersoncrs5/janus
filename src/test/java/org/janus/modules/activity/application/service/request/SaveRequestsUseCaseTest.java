package org.janus.modules.activity.application.service.request;

import org.janus.modules.activity.RequestSamples;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.modules.activity.port.out.RequestLogRepository;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.support.CapturedLog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SaveRequestsUseCase")
class SaveRequestsUseCaseTest {

    private static final RequestRecord FIRST = RequestSamples.request().path("/first").build();
    private static final RequestRecord SECOND = RequestSamples.request().path("/second").build();

    @Mock
    RequestBuffer buffer;

    @Mock
    RequestLogRepository repository;

    @InjectMocks
    SaveRequestsUseCase useCase;

    @Test
    @DisplayName("saves until nothing waits")
    void all() {
        when(buffer.take()).thenReturn(List.of(FIRST), List.of(SECOND), List.of());

        useCase.execute();

        InOrder order = inOrder(repository);
        order.verify(repository).insertAll(List.of(FIRST));
        order.verify(repository).insertAll(List.of(SECOND));
        verifyNoMoreInteractions(repository);
    }

    @Test
    @DisplayName("loses nothing while the database is out, and saves in order when it is back")
    void databaseOut() {
        when(buffer.take()).thenReturn(List.of(FIRST), List.of(SECOND), List.of());
        doThrow(new UnavailableException("The database does not answer", null)).doNothing()
                .when(repository).insertAll(List.of(FIRST));

        assertThatExceptionOfType(UnavailableException.class).isThrownBy(() -> useCase.execute());
        verify(buffer, times(1)).take();

        useCase.execute();

        InOrder order = inOrder(repository);
        order.verify(repository, times(2)).insertAll(List.of(FIRST));
        order.verify(repository).insertAll(List.of(SECOND));
        verify(buffer, never()).lose(anyInt());
    }

    @Test
    @DisplayName("goes on without requests that the database will never take")
    void broken() {
        when(buffer.take()).thenReturn(List.of(FIRST, FIRST), List.of(SECOND), List.of());
        doThrow(new IllegalStateException("A bug")).when(repository).insertAll(List.of(FIRST, FIRST));

        try (CapturedLog log = new CapturedLog(SaveRequestsUseCase.class)) {
            useCase.execute();
            assertThat(log.lines()).singleElement(STRING).startsWith("ERROR 2 requests cannot be saved");
        }

        verify(buffer).lose(2);
        verify(repository).insertAll(List.of(SECOND));
    }
}
