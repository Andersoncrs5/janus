package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.application.service.link.ConfirmedEmails;
import org.janus.modules.identity.application.service.link.EmailLinks;
import org.janus.modules.identity.application.service.link.LinkRequests;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RecoverPasswordUseCase")
class RecoverPasswordUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email("ana@janus.org").build();
    private static final EmailLink LINK =
            new EmailLink(USER.getId(), LinkPurpose.CHOOSE_PASSWORD, "ana@janus.org");

    @Mock
    LinkRequests requests;

    @Mock
    EmailLinks links;

    @Mock
    ISetPasswordUseCase setPassword;

    @Mock
    ConfirmedEmails confirmedEmails;

    @Mock
    UserRepository users;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    RecoverPasswordUseCase useCase;

    @Captor
    ArgumentCaptor<Consumer<UserEntity>> send;

    @Test
    @DisplayName("sends the link to who asks for it")
    void requests() {
        Result<Void> accepted = Result.accepted();
        when(requests.request(eq("ana@janus.org"), eq(CLIENT), any())).thenReturn(accepted);

        assertThat(useCase.request("ana@janus.org", CLIENT)).isSameAs(accepted);

        verify(requests).request(any(), any(), send.capture());
        send.getValue().accept(USER);
        verify(links).sendPasswordReset(USER);
    }

    @Test
    @DisplayName("sets the password, and then knows that the mailbox belongs to the user")
    void completes() {
        USER.setIsEmailVerified(false);
        when(users.findById(USER.getId())).thenReturn(Optional.of(USER));
        when(links.open(LinkPurpose.CHOOSE_PASSWORD, "token")).thenReturn(Result.ok(LINK));
        when(setPassword.execute(USER.getId(), "the password")).thenReturn(Result.ok());
        when(confirmedEmails.confirm(LINK)).thenReturn(Result.ok(USER));

        assertThat(useCase.complete("token", "the password")).returns(200, Result::getStatus);

        InOrder order = inOrder(links, setPassword, confirmedEmails, events);
        order.verify(links).open(LinkPurpose.CHOOSE_PASSWORD, "token");
        order.verify(setPassword).execute(USER.getId(), "the password");
        order.verify(links).forget(USER.getId(), LinkPurpose.values());
        order.verify(events).fire(new AccountClaimed(USER.getId()));
        order.verify(confirmedEmails).confirm(LINK);
    }

    @Test
    @DisplayName("takes nothing away from who confirmed the e-mail before")
    void confirmedBefore() {
        USER.setIsEmailVerified(true);
        when(users.findById(USER.getId())).thenReturn(Optional.of(USER));
        when(links.open(LinkPurpose.CHOOSE_PASSWORD, "token")).thenReturn(Result.ok(LINK));
        when(setPassword.execute(USER.getId(), "the password")).thenReturn(Result.ok());
        when(confirmedEmails.confirm(LINK)).thenReturn(Result.ok(USER));

        assertThat(useCase.complete("token", "the password").isSuccess()).isTrue();

        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("changes nothing with a link that does not work anymore")
    void usedLink() {
        when(links.open(LinkPurpose.CHOOSE_PASSWORD, "token")).thenReturn(Result.badRequest("used"));

        assertThat(useCase.complete("token", "the password").getError()).isEqualTo("used");
        verifyNoInteractions(setPassword, confirmedEmails);
    }

    @Test
    @DisplayName("says why a password is not good enough")
    void weakPassword() {
        when(links.open(LinkPurpose.CHOOSE_PASSWORD, "token")).thenReturn(Result.ok(LINK));
        when(setPassword.execute(USER.getId(), "weak")).thenReturn(Result.badRequest("weak"));

        assertThat(useCase.complete("token", "weak").getError()).isEqualTo("weak");
        verify(links, never()).forget(any(), any());
        verifyNoInteractions(confirmedEmails);
    }
}
