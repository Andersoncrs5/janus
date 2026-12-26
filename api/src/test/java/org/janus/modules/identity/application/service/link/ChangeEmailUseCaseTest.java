package org.janus.modules.identity.application.service.link;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ChangeEmailUseCase")
class ChangeEmailUseCaseTest {

    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email("old@janus.org").build();

    @Mock
    UserRepository users;

    @Mock
    LinkRequests requests;

    @Mock
    EmailLinks links;

    @InjectMocks
    ChangeEmailUseCase useCase;

    @Test
    @DisplayName("changes nothing yet: it sends a link to the new address")
    void sendsLink() {
        when(users.findById(USER.getId())).thenReturn(Optional.of(USER));
        when(requests.attempt(USER)).thenReturn(Optional.empty());

        assertThat(useCase.execute(USER.getId(), " New@Janus.org ").getStatus()).isEqualTo(202);

        verify(links).sendEmailChange(USER, "new@janus.org");
        verify(users, never()).save(any());
    }

    @Test
    @DisplayName("refuses an address that belongs to an account")
    void taken() {
        when(users.findById(USER.getId())).thenReturn(Optional.of(USER));
        when(users.findByEmail("taken@janus.org")).thenReturn(Optional.of(UserEntity.builder().build()));

        assertThat(useCase.execute(USER.getId(), "taken@janus.org"))
                .returns(409, Result::getStatus)
                .returns("Email already exists", Result::getError);
        verifyNoInteractions(requests, links);
    }

    @Test
    @DisplayName("makes who asks too often wait")
    void tooOften() {
        when(users.findById(USER.getId())).thenReturn(Optional.of(USER));
        when(requests.attempt(USER)).thenReturn(Optional.of(Duration.ofMinutes(5)));

        assertThat(useCase.execute(USER.getId(), "new@janus.org"))
                .returns(429, Result::getStatus)
                .returns(Duration.ofMinutes(5), Result::getRetryAfter);
        verifyNoInteractions(links);
    }

    @Test
    @DisplayName("needs a user")
    void unknownUser() {
        when(users.findById(USER.getId())).thenReturn(Optional.empty());

        assertThat(useCase.execute(USER.getId(), "new@janus.org").getStatus()).isEqualTo(404);
        verifyNoInteractions(requests, links);
    }
}
