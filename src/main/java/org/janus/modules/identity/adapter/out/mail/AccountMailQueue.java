package org.janus.modules.identity.adapter.out.mail;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.UriBuilder;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.out.AccountMail;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.port.in.message.INotifyUseCase;
import org.janus.shared.infrastructure.properties.LinkProperties;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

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

    private final INotifyUseCase notifyUser;
    private final LinkProperties properties;

    @Override
    public void resetPassword(UUID userId, String email, String token) {
        Duration lifetime = properties.resetPasswordLifetime();
        notifyUser.execute(link("reset-password", userId, email, lifetime)
                .subject("Reset your password")
                .text(List.of("Somebody asked to reset the password of your account. If it was you, go on here:"))
                .action(action("Choose another password", properties.resetPasswordPage(), token))
                .advice(List.of("The link works once, for " + Words.of(lifetime) + ".",
                        "If it was not you, ignore this message. Your password stays the same."))
                .build());
    }

    @Override
    public void invite(UUID userId, String email, String token) {
        Duration lifetime = properties.invitationLifetime();
        notifyUser.execute(link("invitation", userId, email, lifetime)
                .subject("Choose your password")
                .text(List.of("There is a new account with this address. Choose a password to start using it:"))
                .action(action("Choose a password", properties.resetPasswordPage(), token))
                .advice(List.of("The link works once, for " + Words.of(lifetime) + ".",
                        "If you do not know what this is about, ignore this message."))
                .build());
    }

    @Override
    public void confirmEmail(UUID userId, String email, String token) {
        Duration lifetime = properties.confirmEmailLifetime();
        notifyUser.execute(link("confirm-email", userId, email, lifetime)
                .subject("Confirm your e-mail")
                .text(List.of("There is a new account with this address. If it is yours, confirm the address:"))
                .action(action("Confirm e-mail", properties.confirmEmailPage(), token))
                .advice(List.of("The link works for " + Words.of(lifetime) + ".",
                        "If it was not you, ignore this message."))
                .build());
    }

    @Override
    public void confirmNewEmail(UUID userId, String email, String token) {
        Duration lifetime = properties.confirmEmailLifetime();
        notifyUser.execute(link("confirm-new-email", userId, email, lifetime)
                .subject("Confirm your new e-mail")
                .text(List.of("Somebody asked to use this address in their account. If it was you, confirm it:"))
                .action(action("Confirm e-mail", properties.confirmEmailPage(), token))
                .advice(List.of("The link works for " + Words.of(lifetime)
                                + ". The account keeps the old address until then.",
                        "If it was not you, ignore this message."))
                .build());
    }

    @Override
    public void emailChanged(UUID userId, String previousEmail) {
        notifyUser.execute(Notification.builder()
                .template("email-changed")
                .userId(userId)
                .email(previousEmail)
                .urgent(true)
                .subject("The e-mail of your account changed")
                .text(List.of("Your account has another e-mail now. The one before does not work anymore to log in or "
                        + "to reset the password."))
                .advice(List.of("If it was not you, tell the people who run this service."))
                .usefulFor(NEWS)
                .build());
    }

    private static Notification.NotificationBuilder link(
            String template, UUID userId, String email, Duration lifetime) {
        return Notification.builder().template(template).userId(userId).email(email).usefulFor(lifetime);
    }

    private static Notification.Action action(String label, URI page, String token) {
        return new Notification.Action(
                label, UriBuilder.fromUri(page).queryParam("token", token).build().toString(), true);
    }
}
