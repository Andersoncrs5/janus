package org.janus.modules.notification.adapter.out.mail;

import io.quarkus.mailer.Mail;
import io.quarkus.mailer.reactive.ReactiveMailer;
import io.smallrye.mutiny.Uni;
import io.vertx.ext.mail.SMTPException;
import org.janus.modules.notification.domain.email.Delivery;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.ConnectException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SmtpEmailSender")
class SmtpEmailSenderTest {

    private static final UUID ID = UUID.randomUUID();
    private static final EmailMessage EMAIL = new EmailMessage("ana@example.org", "Hello", List.of("Hi."), null, List.of());

    @Mock
    ReactiveMailer mailer;

    @Mock
    EmailLayout layout;

    @Spy
    TokenProperties tokens = ConfigMappings.of(TokenProperties.class,
            Map.of("janus.security.token.issuer", "https://id.janus.org/sso"));

    @InjectMocks
    SmtpEmailSender sender;

    @Captor
    ArgumentCaptor<Mail> mail;

    @Test
    @DisplayName("sends text and HTML, says that no person wrote it and gives the same id at each attempt")
    void sends() {
        when(layout.text(EMAIL)).thenReturn("text");
        when(layout.html(EMAIL)).thenReturn("<p>html</p>");
        when(mailer.send(any(Mail.class))).thenReturn(Uni.createFrom().voidItem());

        assertThat(sender.send(ID, EMAIL)).isEqualTo(Delivery.SENT);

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
                argumentSet("the mailbox does not exist", smtp(550), Delivery.REFUSED),
                argumentSet("the server does not like the message", smtp(554), Delivery.REFUSED),
                argumentSet("the server is busy", smtp(451), Delivery.FAILED),
                argumentSet("the password of the server is wrong", smtp(535), Delivery.FAILED),
                argumentSet("there is no server", new ConnectException("Connection refused"), Delivery.FAILED),
                argumentSet("the server does not answer", new TimeoutException(), Delivery.FAILED));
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
