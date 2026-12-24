package org.janus.modules.identity.adapter.out.mail;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.UriBuilder;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.out.AccountMail;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.port.in.email.IQueueEmailUseCase;
import org.janus.shared.infrastructure.properties.LinkProperties;

import java.net.URI;
import java.time.Duration;
import java.util.List;

/**
 * Says nothing that a user wrote, such as a name: anybody can create an account with the address of somebody else, and
 * would send them any text.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AccountMailQueue implements AccountMail {

    /**
     * How long it makes sense to tell somebody what happened.
     */
    private static final Duration NEWS = Duration.ofDays(1);

    private final IQueueEmailUseCase queueEmail;
    private final LinkProperties properties;

    @Override
    public void resetPassword(String email, String token) {
        Duration lifetime = properties.resetPasswordLifetime();
        queueEmail.execute(new EmailMessage(
                email,
                "Reset your password",
                List.of("Somebody asked to reset the password of your account. If it was you, go on here:"),
                new EmailMessage.Action("Choose another password", link(properties.resetPasswordPage(), token)),
                List.of("The link works once, for " + Words.of(lifetime) + ".",
                        "If it was not you, ignore this message. Your password stays the same.")), lifetime);
    }

    @Override
    public void invite(String email, String token) {
        Duration lifetime = properties.invitationLifetime();
        queueEmail.execute(new EmailMessage(
                email,
                "Choose your password",
                List.of("There is a new account with this address. Choose a password to start using it:"),
                new EmailMessage.Action("Choose a password", link(properties.resetPasswordPage(), token)),
                List.of("The link works once, for " + Words.of(lifetime) + ".",
                        "If you do not know what this is about, ignore this message.")), lifetime);
    }

    @Override
    public void confirmEmail(String email, String token) {
        Duration lifetime = properties.confirmEmailLifetime();
        queueEmail.execute(new EmailMessage(
                email,
                "Confirm your e-mail",
                List.of("There is a new account with this address. If it is yours, confirm the address:"),
                new EmailMessage.Action("Confirm e-mail", link(properties.confirmEmailPage(), token)),
                List.of("The link works for " + Words.of(lifetime) + ".",
                        "If it was not you, ignore this message.")), lifetime);
    }

    @Override
    public void confirmNewEmail(String email, String token) {
        Duration lifetime = properties.confirmEmailLifetime();
        queueEmail.execute(new EmailMessage(
                email,
                "Confirm your new e-mail",
                List.of("Somebody asked to use this address in their account. If it was you, confirm it:"),
                new EmailMessage.Action("Confirm e-mail", link(properties.confirmEmailPage(), token)),
                List.of("The link works for " + Words.of(lifetime) + ". The account keeps the old address until then.",
                        "If it was not you, ignore this message.")), lifetime);
    }

    @Override
    public void emailChanged(String previousEmail) {
        queueEmail.execute(new EmailMessage(
                previousEmail,
                "The e-mail of your account changed",
                List.of("Your account has another e-mail now. This one does not work anymore to log in or to reset the "
                        + "password."),
                null,
                List.of("If it was not you, tell the people who run this service.")), NEWS);
    }

    private static String link(URI page, String token) {
        return UriBuilder.fromUri(page).queryParam("token", token).build().toString();
    }
}
