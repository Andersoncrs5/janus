package org.janus.modules.notification.adapter.out.mail;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.reactive.ReactiveMailer;
import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.mutiny.Uni;
import io.vertx.ext.mail.SMTPException;
import org.janus.modules.notification.domain.email.Delivery;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.shared.infrastructure.properties.OutboundProperties;
import org.janus.shared.infrastructure.properties.PublicAddressSamples;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import java.net.ConnectException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@QuarkusTest
@Tag("integration")
@DisplayName("SmtpEmailSender")
class SmtpEmailSenderTest {

    private static final UUID ID = UUID.randomUUID();
    private static final EmailMessage EMAIL = new EmailMessage("ana@example.org", "Hello", List.of("Hi."), null, List.of());

    ReactiveMailer mailer = mock();
    EmailLayout layout = mock();

    TestClock clock = new TestClock();
    SmtpEmailSender sender;

    ArgumentCaptor<Mail> mail = ArgumentCaptor.captor();

    @BeforeEach
    void setUp() {
        sender = new SmtpEmailSender(mailer, layout, PublicAddressSamples.address("https://id.janus.org"),
                ConfigMappings.of(OutboundProperties.class, Map.of("janus.outbound.pause", "PT0.3S")), clock);
    }

    private void serverAnswers(Uni<Void> answer) {
        when(mailer.send(any(Mail.class))).thenReturn(answer);
    }

    private void fails(int times) {
        for (int i = 0; i < times; i++) {
            assertThat(sender.isPaused()).as("before e-mail " + (i + 1)).isFalse();
            assertThat(sender.send(ID, EMAIL).status()).isEqualTo(Delivery.Status.FAILED);
        }
    }

    @Test
    @DisplayName("gives a server that failed four times in a row a pause, and then finds out with one e-mail if it works")
    void pause() {
        serverAnswers(Uni.createFrom().failure(new ConnectException("Connection refused")));
        fails(4);

        assertThat(sender.isPaused()).isTrue();
        assertThat(sender.send(ID, EMAIL))
                .isEqualTo(Delivery.failed("The mail server did not work the last times, and gets a pause"));
        verify(mailer, times(4)).send(any(Mail.class));

        clock.advance(Duration.ofMillis(300));
        assertThat(sender.isPaused()).isFalse();
        serverAnswers(Uni.createFrom().voidItem());
        await().atMost(Duration.ofSeconds(5)).until(() -> sender.send(ID, EMAIL).equals(Delivery.sent()));
        assertThat(sender.isPaused()).isFalse();
    }

    @Test
    @DisplayName("does not blame the server for an address that does not exist")
    void refusals() {
        serverAnswers(Uni.createFrom().failure(smtp(550)));

        for (int i = 0; i < 10; i++) {
            assertThat(sender.send(ID, EMAIL).status()).isEqualTo(Delivery.Status.REFUSED);
        }

        assertThat(sender.isPaused()).isFalse();
        verify(mailer, times(10)).send(any(Mail.class));
    }

    @Test
    @DisplayName("sends text and HTML, says that no person wrote it and gives the same id at each attempt")
    void sends() {
        when(layout.text(EMAIL)).thenReturn("text");
        when(layout.html(EMAIL)).thenReturn("<p>html</p>");
        when(mailer.send(any(Mail.class))).thenReturn(Uni.createFrom().voidItem());

        assertThat(sender.send(ID, EMAIL)).isEqualTo(Delivery.sent());

        verify(mailer).send(mail.capture());
        assertThat(mail.getValue())
                .returns(List.of("ana@example.org"), Mail::getTo)
                .returns("Hello", Mail::getSubject)
                .returns("text", Mail::getText)
                .returns("<p>html</p>", Mail::getHtml);
        assertThat(mail.getValue().getHeaders())
                .containsEntry("Message-ID", List.of("<" + ID + "@id.janus.org>"))
                .containsEntry("Auto-Submitted", List.of("auto-generated"));
    }

    static Stream<Arguments> problems() {
        return Stream.of(
                argumentSet("the mailbox does not exist", smtp(550),
                        Delivery.refused("The mail server refused it with code 550")),
                argumentSet("the server does not like the message", smtp(554),
                        Delivery.refused("The mail server refused it with code 554")),
                argumentSet("the server is busy", smtp(451),
                        Delivery.failed("The mail server answered with code 451")),
                argumentSet("the password of the server is wrong", smtp(535),
                        Delivery.failed("The mail server answered with code 535")),
                argumentSet("there is no server", new ConnectException("Connection refused"),
                        Delivery.failed("java.net.ConnectException: Connection refused")),
                argumentSet("the server does not answer", new TimeoutException(),
                        Delivery.failed("java.util.concurrent.TimeoutException")));
    }

    private static SMTPException smtp(int code) {
        return new SMTPException("no", code, List.of(code + " no"), code >= 500);
    }

    @ParameterizedTest
    @MethodSource("problems")
    @DisplayName("tells what is worth another attempt from what the server will never take")
    void problems(Throwable problem, Delivery delivery) {
        when(mailer.send(any(Mail.class))).thenReturn(Uni.createFrom().failure(problem));

        assertThat(sender.send(ID, EMAIL)).isEqualTo(delivery);
    }
}
