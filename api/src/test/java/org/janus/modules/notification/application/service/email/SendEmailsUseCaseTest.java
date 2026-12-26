package org.janus.modules.notification.application.service.email;

import org.janus.modules.notification.domain.email.Delivery;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.modules.notification.port.out.EmailSender;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SendEmailsUseCase")
class SendEmailsUseCaseTest {

    private static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";
    private static final EmailMessage EMAIL =
            new EmailMessage("ana@example.org", "Hello", List.of("Hi."), null, List.of());

    @Mock
    EmailRepository repository;

    @Mock
    EmailContents contents;

    @Mock
    EmailSender sender;

    @Mock
    DeadLetters deadLetters;

    @Mock
    EmailLetters letters;

    @Mock
    DeliveryMetrics deliveries;

    @Spy
    TestClock clock = new TestClock();

    @Captor
    ArgumentCaptor<OffsetDateTime> next;

    @InjectMocks
    SendEmailsUseCase useCase;

    private QueuedEmail queued(int attempts) {
        return new QueuedEmail(UUID.randomUUID(), "sealed", attempts,
                clock.now().minusHours(1), clock.now(), clock.now().plusDays(1), TRACEPARENT);
    }

    private DeadLetter letterOf(QueuedEmail email, String reason) {
        DeadLetter letter = new DeadLetter(email.id(), "emails", "Hello", null, "{}", reason,
                email.createdAt(), clock.now(), null);
        when(letters.of(email, reason)).thenReturn(letter);
        return letter;
    }

    private void givenQueue(QueuedEmail first, QueuedEmail... others) {
        when(contents.open(any())).thenReturn(EMAIL);
        when(repository.claim(any(), any())).thenReturn(Optional.of(first),
                Stream.concat(Arrays.stream(others).map(Optional::of), Stream.of(Optional.empty()))
                        .toArray(Optional[]::new));
    }

    @Test
    @DisplayName("takes no e-mail from the queue while the mail server gets a pause, so that none of them loses an attempt")
    void pause() {
        when(sender.isPaused()).thenReturn(true);

        useCase.execute();

        verifyNoInteractions(repository, deliveries);
    }

    @Test
    @DisplayName("sends one e-mail at a time, which nobody else can take meanwhile, and then forgets it")
    void sends() {
        QueuedEmail first = queued(1);
        QueuedEmail second = queued(1);
        givenQueue(first, second);
        when(sender.send(any(), eq(EMAIL))).thenReturn(Delivery.sent());

        useCase.execute();

        InOrder order = inOrder(repository, sender, deliveries);
        for (QueuedEmail email : List.of(first, second)) {
            order.verify(repository).claim(clock.now(), clock.now().plusMinutes(2));
            order.verify(sender).send(email.id(), EMAIL);
            order.verify(repository).delete(email.id());
            order.verify(deliveries).count("emails", Outcome.DELIVERED);
        }
        order.verify(repository).claim(any(), any());
        order.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("sends each e-mail in the trace of the request that it comes from")
    void traces() {
        givenQueue(queued(1));
        when(sender.send(any(), any())).thenAnswer(_ -> {
            assertThat(RequestTrace.current()).isEqualTo(TRACEPARENT);
            return Delivery.sent();
        });

        useCase.execute();

        verify(deliveries).count("emails", Outcome.DELIVERED);
        assertThat(RequestTrace.current()).isNull();
    }

    @Test
    @DisplayName("does nothing when no e-mail waits")
    void nothing() {
        when(repository.claim(any(), any())).thenReturn(Optional.empty());

        useCase.execute();

        verify(sender, never()).send(any(), any());
    }

    @ParameterizedTest(name = "after attempt {0} waits {1}")
    @CsvSource({"1, PT30S", "3, PT2M", "2000, PT1H"})
    @DisplayName("tries again later when something is wrong, after a longer wait each time, and leaves the others for then")
    void triesAgain(int attempts, Duration wait) {
        QueuedEmail email = queued(attempts);
        givenQueue(email, queued(1));
        when(sender.send(email.id(), EMAIL)).thenReturn(Delivery.failed("Nobody answers"));

        useCase.execute();

        verify(repository).postpone(eq(email.id()), next.capture());
        assertThat(next.getValue())
                .isBetween(clock.now().plus(wait), clock.now().plus(wait.multipliedBy(6).dividedBy(5)));
        verify(deliveries).count("emails", Outcome.POSTPONED);
        verify(repository, never()).delete(any());
        verify(repository, times(1)).claim(any(), any());
        verifyNoInteractions(deadLetters);
    }

    @Test
    @DisplayName("gives up when the next attempt would come too late")
    void tooLate() {
        QueuedEmail email = queued(1).toBuilder().expiresAt(clock.now().plusSeconds(30)).build();
        givenQueue(email);
        when(sender.send(email.id(), EMAIL)).thenReturn(Delivery.failed("Nobody answers"));
        DeadLetter letter = letterOf(email, "Attempt 1 was the last one. Nobody answers");

        useCase.execute();

        InOrder order = inOrder(deadLetters, repository);
        order.verify(deadLetters).keep(letter);
        order.verify(repository).delete(email.id());
        verify(repository, never()).postpone(any(), any());
        verify(deliveries).count("emails", Outcome.GIVEN_UP);
    }

    @Test
    @DisplayName("does not insist when the mail server does not want the e-mail, and goes on with the others")
    void refused() {
        QueuedEmail refused = queued(1);
        QueuedEmail other = queued(1);
        givenQueue(refused, other);
        when(sender.send(refused.id(), EMAIL)).thenReturn(Delivery.refused("The mail server refused it with code 550"));
        when(sender.send(other.id(), EMAIL)).thenReturn(Delivery.sent());

        DeadLetter letter = letterOf(refused, "The mail server refused it with code 550");

        useCase.execute();

        InOrder order = inOrder(deadLetters, repository);
        order.verify(deadLetters).keep(letter);
        order.verify(repository).delete(refused.id());
        verify(deliveries).count("emails", Outcome.REFUSED);
        verify(repository).delete(other.id());
        verify(deliveries).count("emails", Outcome.DELIVERED);
        verify(repository, never()).postpone(any(), any());
    }
}
