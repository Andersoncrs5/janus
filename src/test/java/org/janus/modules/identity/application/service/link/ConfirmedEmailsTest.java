package org.janus.modules.identity.application.service.link;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.EmailChanged;
import org.janus.modules.identity.domain.event.EmailVerified;
import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.modules.identity.port.out.AccountMail;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ConfirmedEmails")
class ConfirmedEmailsTest {

    private static final UUID ID = UUID.randomUUID();
    private static final EmailLink LINK = new EmailLink(ID, LinkPurpose.CONFIRM_EMAIL, "ana@janus.org");

    @Mock
    UserRepository repository;

    @Mock
    EmailLinks links;

    @Mock
    AccountMail mail;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ConfirmedEmails confirmedEmails;

    private static UserEntity user(boolean verified) {
        return UserEntity.builder().id(ID).email("ana@janus.org").isEmailVerified(verified).build();
    }

    @Test
    @DisplayName("marks the e-mail of the user and tells the others")
    void confirms() {
        UserEntity user = user(false);
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(user));
        when(repository.save(user)).thenReturn(user);

        assertThat(confirmedEmails.confirm(LINK).getData()).isSameAs(user);

        assertThat(user.getIsEmailVerified()).isTrue();
        InOrder order = inOrder(repository, events);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(repository).save(user);
        order.verify(events).fire(new EmailVerified(ID));
    }

    @Test
    @DisplayName("has nothing to do when it was already confirmed")
    void already() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(user(true)));

        assertThat(confirmedEmails.confirm(LINK).isSuccess()).isTrue();
        verify(repository, never()).save(any());
        verifyNoInteractions(links, mail, events);
    }

    @Test
    @DisplayName("needs a user")
    void unknown() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());

        assertThat(confirmedEmails.confirm(LINK).getStatus()).isEqualTo(404);
        verifyNoInteractions(events);
    }

    private static final EmailLink TO_ANOTHER = new EmailLink(ID, LinkPurpose.CONFIRM_EMAIL, "new@janus.org");

    @Test
    @DisplayName("gives the user the address that the link went to, ends the links to others and tells the old address")
    void changes() {
        UserEntity user = user(false);
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(user));
        when(repository.save(user)).thenReturn(user);

        assertThat(confirmedEmails.confirm(TO_ANOTHER).getData()).isSameAs(user);

        assertThat(user)
                .returns("new@janus.org", UserEntity::getEmail)
                .returns(true, UserEntity::getIsEmailVerified);
        InOrder order = inOrder(repository, links, mail, events);
        order.verify(repository).save(user);
        order.verify(links).keepOnly(ID, "new@janus.org");
        order.verify(mail).emailChanged(ID, "ana@janus.org");
        order.verify(events).fire(new EmailChanged(ID));
    }

    @Test
    @DisplayName("changes the address before anybody confirms it, when who asks for it may do so")
    void unconfirmed() {
        UserEntity user = user(true);
        when(repository.save(user)).thenReturn(user);

        assertThat(confirmedEmails.change(user, "new@janus.org", false).getData()).isSameAs(user);

        assertThat(user)
                .returns("new@janus.org", UserEntity::getEmail)
                .returns(false, UserEntity::getIsEmailVerified);
        verify(mail).emailChanged(ID, "ana@janus.org");
    }

    @Test
    @DisplayName("is a conflict when somebody got the address in the meantime")
    void takenMeanwhile() {
        UserEntity user = user(true);
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(user));
        when(repository.save(user)).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.UNIQUE, "uk_users_active_email"));

        assertThat(confirmedEmails.confirm(TO_ANOTHER))
                .returns(409, Result::getStatus)
                .returns("Email already exists", Result::getError);
        verifyNoInteractions(links, mail, events);
    }
}
