package org.janus.modules.identity.application.service.link;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.modules.identity.port.out.AccountMail;
import org.janus.modules.identity.port.out.EmailLinkRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.LinkProperties;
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

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("EmailLinks")
class EmailLinksTest {

    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email("ana@janus.org").build();

    @Mock
    EmailLinkRepository repository;

    @Mock
    AccountMail mail;

    @Spy
    LinkProperties properties = ConfigMappings.of(LinkProperties.class, Map.of(
            "janus.links.reset-password-page", "https://id.janus.org/reset-password",
            "janus.links.confirm-email-page", "https://id.janus.org/confirm-email"));

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    EmailLinks links;

    @Captor
    ArgumentCaptor<String> hash;

    @Captor
    ArgumentCaptor<String> token;

    @Test
    @DisplayName("sends the link to reset the password, and keeps only the hash of its token")
    void sendsPasswordReset() {
        OffsetDateTime expiresAt = clock.now().plusMinutes(30);

        links.sendPasswordReset(USER);

        InOrder order = inOrder(repository, mail);
        order.verify(repository).insert(
                eq(new EmailLink(USER.getId(), LinkPurpose.CHOOSE_PASSWORD, "ana@janus.org")),
                hash.capture(),
                eq(expiresAt));
        order.verify(mail).resetPassword(eq(USER.getId()), eq("ana@janus.org"), token.capture());
        assertThat(hash.getValue()).isEqualTo(SecretTokens.hash(token.getValue()));
    }

    @Test
    @DisplayName("opens a link that still works")
    void opens() {
        EmailLink link = new EmailLink(USER.getId(), LinkPurpose.CHOOSE_PASSWORD, "ana@janus.org");
        when(repository.findForUpdate(LinkPurpose.CHOOSE_PASSWORD, SecretTokens.hash("token"), clock.now()))
                .thenReturn(Optional.of(link));

        assertThat(links.open(LinkPurpose.CHOOSE_PASSWORD, "token").getData()).isSameAs(link);
    }

    @Test
    @DisplayName("does not open a link that expired, was used or never existed")
    void doesNotOpen() {
        when(repository.findForUpdate(any(), any(), any())).thenReturn(Optional.empty());

        assertThat(links.open(LinkPurpose.CHOOSE_PASSWORD, "token"))
                .returns(400, Result::getStatus)
                .returns("invalid_link", Result::getCode)
                .returns("This link does not work anymore. Ask for another one", Result::getError);
    }

    @Test
    @DisplayName("forgets the links that are for the given things")
    void forgets() {
        links.forget(USER.getId(), LinkPurpose.CHOOSE_PASSWORD, LinkPurpose.CONFIRM_EMAIL);

        verify(repository).delete(USER.getId(), Set.of(LinkPurpose.CHOOSE_PASSWORD, LinkPurpose.CONFIRM_EMAIL));
    }

    @Test
    @DisplayName("stop working when the password changes and when the account is over")
    void forgetsAll() {
        links.forgetAll(new PasswordChanged(USER.getId()));
        links.forgetAll(new UserDeactivated(USER.getId()));
        links.forgetAll(new UserDeleted(USER.getId()));

        verify(repository, times(3)).delete(USER.getId(), Set.of(LinkPurpose.values()));
    }

    @Test
    @DisplayName("sends the link that confirms an e-mail, which works for a day")
    void sendsConfirmation() {
        OffsetDateTime expiresAt = clock.now().plusDays(1);

        links.sendConfirmation(USER);

        InOrder order = inOrder(repository, mail);
        order.verify(repository).insert(
                eq(new EmailLink(USER.getId(), LinkPurpose.CONFIRM_EMAIL, "ana@janus.org")),
                hash.capture(),
                eq(expiresAt));
        order.verify(mail).confirmEmail(eq(USER.getId()), eq("ana@janus.org"), token.capture());
        assertThat(hash.getValue()).isEqualTo(SecretTokens.hash(token.getValue()));
    }

    @Test
    @DisplayName("sends the link that lets a new user choose the password, which works for a week")
    void sendsInvitation() {
        OffsetDateTime expiresAt = clock.now().plusDays(7);

        links.sendInvitation(USER);

        InOrder order = inOrder(repository, mail);
        order.verify(repository).insert(
                eq(new EmailLink(USER.getId(), LinkPurpose.CHOOSE_PASSWORD, "ana@janus.org")),
                hash.capture(),
                eq(expiresAt));
        order.verify(mail).invite(eq(USER.getId()), eq("ana@janus.org"), token.capture());
        assertThat(hash.getValue()).isEqualTo(SecretTokens.hash(token.getValue()));
    }

    @Test
    @DisplayName("sends the link that changes the e-mail to the new address")
    void sendsEmailChange() {
        OffsetDateTime expiresAt = clock.now().plusDays(1);

        links.sendEmailChange(USER, "new@janus.org");

        InOrder order = inOrder(repository, mail);
        order.verify(repository).insert(
                eq(new EmailLink(USER.getId(), LinkPurpose.CONFIRM_EMAIL, "new@janus.org")),
                hash.capture(),
                eq(expiresAt));
        order.verify(mail).confirmNewEmail(eq(USER.getId()), eq("new@janus.org"), token.capture());
        assertThat(hash.getValue()).isEqualTo(SecretTokens.hash(token.getValue()));
    }

    @Test
    @DisplayName("can end the links that went to other addresses")
    void keepsOnly() {
        links.keepOnly(USER.getId(), "new@janus.org");

        verify(repository).deleteOtherAddresses(USER.getId(), "new@janus.org");
    }
}
