package org.janus.modules.notification.application.service.email;

import io.opentelemetry.context.Scope;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("QueueEmailUseCase")
class QueueEmailUseCaseTest {

    private static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";
    private static final EmailMessage EMAIL = new EmailMessage(
            "ana@example.org", "Reset your password", List.of("Somebody asked."),
            new EmailMessage.Action("Choose a new password", "https://id.janus.org/reset?token=secret"), List.of("Bye."));

    @Mock
    EmailRepository repository;

    @Mock
    EmailContents contents;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    QueueEmailUseCase useCase;

    @Captor
    ArgumentCaptor<UUID> sealedFor;

    @Captor
    ArgumentCaptor<QueuedEmail> queued;

    @Test
    @DisplayName("keeps the e-mail sealed until its time to go, which is now, with the request that it comes from")
    void queues() {
        when(contents.seal(any(), eq(EMAIL))).thenReturn("sealed");

        try (Scope _ = RequestTrace.resume(TRACEPARENT)) {
            useCase.execute(EMAIL, Duration.ofMinutes(30));
        }

        InOrder order = inOrder(contents, repository);
        order.verify(contents).seal(sealedFor.capture(), eq(EMAIL));
        order.verify(repository).insert(queued.capture());
        assertThat(queued.getValue()).isEqualTo(new QueuedEmail(
                sealedFor.getValue(), "sealed", 0, clock.now(), clock.now(), clock.now().plusMinutes(30), TRACEPARENT));
    }
}
