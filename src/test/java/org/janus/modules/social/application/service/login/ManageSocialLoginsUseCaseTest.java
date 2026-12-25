package org.janus.modules.social.application.service.login;

import jakarta.enterprise.event.Event;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.domain.event.SocialLoginAdded;
import org.janus.modules.social.domain.event.SocialLoginRemoved;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.out.SocialLoginRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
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

import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.social.SocialSamples.login;
import static org.janus.modules.social.SocialSamples.profile;
import static org.janus.shared.domain.exception.DataIntegrityViolationException.Kind.UNIQUE;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageSocialLoginsUseCase")
class ManageSocialLoginsUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    SocialLoginRepository repository;

    @Mock
    Event<DomainEvent> events;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    ManageSocialLoginsUseCase useCase;

    @Captor
    ArgumentCaptor<SocialLoginEntity> saved;

    @Test
    @DisplayName("adds the login, and tells the others without saying who the user is there")
    void adds() {
        UUID id = UUID.randomUUID();
        when(repository.insert(any())).then(call -> {
            SocialLoginEntity login = call.getArgument(0);
            login.setId(id);
            return login;
        });

        Result<SocialLoginEntity> result = useCase.add(USER, profile());

        assertThat(result.getStatus()).isEqualTo(201);
        InOrder order = inOrder(repository, events);
        order.verify(repository).insert(saved.capture());
        order.verify(events).fire(new SocialLoginAdded(USER, id, "google"));
        assertThat(saved.getValue())
                .returns(USER, SocialLoginEntity::getUserId)
                .returns("google", SocialLoginEntity::getProvider)
                .returns("1077", SocialLoginEntity::getSubject)
                .returns("ana@example.org", SocialLoginEntity::getLabel);
    }

    @Test
    @DisplayName("changes nothing when the user has it already")
    void again() {
        SocialLoginEntity login = login(USER);
        when(repository.findByIdentityForUpdate("google", "1077")).thenReturn(Optional.of(login));

        assertThat(useCase.add(USER, profile()).getData()).isSameAs(login);

        verify(repository, never()).insert(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("does not take it away from another user")
    void taken() {
        when(repository.findByIdentityForUpdate("google", "1077")).thenReturn(Optional.of(login(UUID.randomUUID())));

        assertThat(useCase.add(USER, profile()))
                .returns(409, Result::getStatus)
                .returns("social_login_taken", Result::getCode);

        verify(repository, never()).insert(any());
    }

    @Test
    @DisplayName("does not take it away from a user who gets it at the same time")
    void race() {
        when(repository.insert(any())).thenThrow(violationOf(UNIQUE, "uk_social_logins_identity"));

        assertThat(useCase.add(USER, profile())).returns("social_login_taken", Result::getCode);
    }

    @Test
    @DisplayName("lets nobody have more than anybody needs")
    void tooMany() {
        when(repository.findByUserId(USER)).thenReturn(Collections.nCopies(10, login(USER)));

        assertThat(useCase.add(USER, profile()))
                .returns(409, Result::getStatus)
                .returns("too_many_social_logins", Result::getCode);
    }

    @Test
    @DisplayName("knows whose account it is, and remembers when it was used and how the user is called there now")
    void owner() {
        SocialLoginEntity login = login(USER);
        login.setLabel("old@example.org");
        when(repository.findByIdentityForUpdate("google", "1077")).thenReturn(Optional.of(login));

        assertThat(useCase.recognize(profile())).contains(USER);

        verify(repository).save(saved.capture());
        assertThat(saved.getValue())
                .returns("ana@example.org", SocialLoginEntity::getLabel)
                .returns(clock.now(), SocialLoginEntity::getLastUsedAt);
        assertThat(useCase.recognize(new SocialProfile("github", "1077", null, false, null))).isEmpty();
    }

    @Test
    @DisplayName("removes it and tells the others")
    void removes() {
        SocialLoginEntity login = login(USER);
        when(repository.findByIdForUpdate(login.getId())).thenReturn(Optional.of(login));

        assertThat(useCase.remove(USER, login.getId()).isSuccess()).isTrue();

        InOrder order = inOrder(repository, events);
        order.verify(repository).deleteForceById(login.getId());
        order.verify(events).fire(new SocialLoginRemoved(USER, login.getId(), "google"));
    }

    @Test
    @DisplayName("does not tell that somebody else has it")
    void ofSomebodyElse() {
        SocialLoginEntity login = login(UUID.randomUUID());
        when(repository.findByIdForUpdate(login.getId())).thenReturn(Optional.of(login));

        assertThat(useCase.remove(USER, login.getId())).returns(404, Result::getStatus);
        assertThat(useCase.remove(USER, UUID.randomUUID())).returns(404, Result::getStatus);

        verify(repository, never()).deleteForceById(any());
        verifyNoInteractions(events);
    }
}
