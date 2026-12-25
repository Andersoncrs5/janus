package org.janus.modules.identity.application.service.personal;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.application.dto.personal.PersonalDataDTO;
import org.janus.modules.identity.domain.event.UserDataCopied;
import org.janus.modules.identity.port.out.PersonalDataRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.properties.PersonalDataProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManagePersonalDataUseCase")
class ManagePersonalDataUseCaseTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final Caller OPERATOR = Caller.builder().type(Caller.Type.SESSION).userId(UUID.randomUUID()).build();

    @Mock
    OperatorLimits limits;
    @Mock
    UserRepository users;
    @Mock
    PersonalDataRepository personalData;
    @Mock
    ErasedUsers erasedUsers;
    @Spy
    PersonalDataProperties properties = ConfigMappings.of(PersonalDataProperties.class,
            Map.of("janus.personal-data.rows-per-copy", "2"));
    @Mock
    Event<DomainEvent> events;
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    ManagePersonalDataUseCase useCase;

    @BeforeEach
    void allowed() {
        when(limits.checkUser(ANA, OPERATOR)).thenReturn(Result.ok());
    }

    @Test
    @DisplayName("gives everything, says what did not fit, and tells that somebody has it now")
    void copies() {
        Map<String, List<Map<String, Object>>> data = Map.of(
                "account", List.of(Map.of("email", "ana@example.com")),
                "loginAttempts", List.of(Map.of("success", true), Map.of("success", false)));
        when(users.existsById(ANA)).thenReturn(true);
        when(personalData.find(ANA, 2)).thenReturn(data);

        assertThat(useCase.copy(ANA, OPERATOR).getData())
                .isEqualTo(new PersonalDataDTO(ANA, clock.now(), data, List.of("loginAttempts")));

        InOrder order = inOrder(limits, events, personalData);
        order.verify(limits).checkUser(ANA, OPERATOR);
        order.verify(events).fire(new UserDataCopied(ANA));
        order.verify(personalData).find(ANA, 2);
    }

    @Test
    @DisplayName("still gives the data of a deleted user, until nobody knows it anymore")
    void deletedUser() {
        when(users.isWaitingForErasure(ANA)).thenReturn(true, false);

        assertThat(useCase.copy(ANA, OPERATOR).isSuccess()).isTrue();
        assertThat(useCase.copy(ANA, OPERATOR)).returns(404, Result::getStatus);

        verify(events).fire(new UserDataCopied(ANA));
    }

    @Test
    @DisplayName("does nothing for an operator who may not act on the user")
    void limits() {
        when(limits.checkUser(ANA, OPERATOR)).thenReturn(Result.forbidden("Not this one"));

        assertThat(useCase.copy(ANA, OPERATOR)).returns(403, Result::getStatus);
        assertThat(useCase.erase(ANA, OPERATOR)).returns(403, Result::getStatus);

        verifyNoInteractions(users, personalData, erasedUsers, events);
    }

    @Test
    @DisplayName("forgets the user")
    void erases() {
        when(erasedUsers.add(ANA)).thenReturn(Result.ok());

        assertThat(useCase.erase(ANA, OPERATOR).isSuccess()).isTrue();

        verify(erasedUsers).add(ANA);
    }
}
