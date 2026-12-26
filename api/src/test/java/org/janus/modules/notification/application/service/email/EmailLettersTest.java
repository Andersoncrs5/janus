package org.janus.modules.notification.application.service.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetterQueue;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("EmailLetters")
class EmailLettersTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";
    private static final EmailMessage NEWS =
            new EmailMessage("ana@example.org", "Your password changed", List.of("Hi."), null, List.of());
    private static final EmailMessage LINK = new EmailMessage("ana@example.org", "Reset your password",
            List.of("Hi."), new EmailMessage.Action("Reset", "https://id.example.org/reset?token=secret"), List.of());

    @Mock
    EmailRepository repository;

    @Mock
    EmailContents contents;

    @Spy
    JsonCodec json = new JsonCodec(new ObjectMapper().registerModule(new JavaTimeModule()));

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    EmailLetters letters;

    private QueuedEmail email;

    @BeforeEach
    void setUp() {
        email = new QueuedEmail(UUID.randomUUID(), "sealed", 7, clock.now().minusHours(1), clock.now(),
                clock.now().plusMinutes(30), TRACEPARENT);
    }

    @Test
    @DisplayName("say what the e-mail was about, but neither who gets it nor what is in it")
    void describe() {
        when(contents.open(email)).thenReturn(LINK);

        DeadLetter letter = letters.of(email, "The mail server refused it");

        assertThat(letters)
                .returns("emails", DeadLetterQueue::name)
                .returns(true, DeadLetterQueue::hasSecrets);
        assertThat(letter)
                .returns(email.id(), DeadLetter::id)
                .returns("emails", DeadLetter::queue)
                .returns("Reset your password", DeadLetter::type)
                .returns(null, DeadLetter::subject)
                .returns("The mail server refused it", DeadLetter::reason)
                .returns(email.createdAt(), DeadLetter::createdAt)
                .returns(clock.now(), DeadLetter::diedAt)
                .returns(TRACEPARENT, DeadLetter::traceparent);
        assertThat(letter.toString()).doesNotContain("ana@example.org", "token=secret");
    }

    @Test
    @DisplayName("put the e-mail in the queue as if nobody had tried it")
    void resend() {
        when(contents.open(any())).thenReturn(LINK);
        DeadLetter letter = letters.of(email, "refused");
        clock.advance(Duration.ofMinutes(10));

        assertThat(letters.resend(letter, OPERATOR).isSuccess()).isTrue();

        verify(repository).insert(email.toBuilder().attempts(0).nextAttemptAt(clock.now()).build());
    }

    @Test
    @DisplayName("give an e-mail without a link another day, because it is still worth to read")
    void renew() {
        when(contents.open(any())).thenReturn(NEWS);
        DeadLetter letter = letters.of(email, "refused");
        clock.advance(Duration.ofDays(3));

        assertThat(letters.resend(letter, OPERATOR).isSuccess()).isTrue();

        verify(repository).insert(email.toBuilder()
                .attempts(0).nextAttemptAt(clock.now()).expiresAt(clock.now().plusDays(1)).build());
    }

    @Test
    @DisplayName("do not send a link that does not work anymore")
    void tooLate() {
        when(contents.open(any())).thenReturn(LINK);
        DeadLetter letter = letters.of(email, "refused");
        clock.advance(Duration.ofMinutes(30));

        assertThat(letters.resend(letter, OPERATOR))
                .returns(409, Result::getStatus)
                .returns("The link in this e-mail does not work anymore", Result::getError);
        verifyNoInteractions(repository);
    }
}
