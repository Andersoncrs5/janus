package org.janus.modules.authorization.application.service.role;

import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Asking whether a role has a name")
class ExistsRoleByNameUseCaseTest {

    @Mock
    RoleRepository repository;

    @InjectMocks
    ExistsRoleByNameUseCase useCase;

    @ParameterizedTest(name = "{0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("answers what the database says")
    void answers(boolean exists) {
        when(repository.existsByName("Billing")).thenReturn(exists);

        assertThat(useCase.execute("Billing"))
                .returns(200, Result::getStatus)
                .returns(exists, Result::getData);
        verifyNoMoreInteractions(repository);
    }
}
