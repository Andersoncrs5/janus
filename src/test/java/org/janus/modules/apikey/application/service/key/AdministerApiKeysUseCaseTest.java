package org.janus.modules.apikey.application.service.key;

import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.application.dto.key.ApiKeyFilterDTO;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.in.key.IManageApiKeysUseCase;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AdministerApiKeysUseCase")
class AdministerApiKeysUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UUID OWNER = UUID.randomUUID();

    @Mock
    ApiKeyRepository repository;
    @Mock
    IManageApiKeysUseCase apiKeys;
    @Mock
    OperatorLimits limits;
    @InjectMocks
    AdministerApiKeysUseCase useCase;

    private final ApiKeyEntity key = ApiKeySamples.keyOf(OWNER, ApiKeySecret.generate(), "users:read");

    @BeforeEach
    void setUp() {
        key.setId(UUID.randomUUID());
    }

    @Test
    @DisplayName("revokes a key after checking whose it is")
    void revokes() {
        when(repository.findById(key.getId())).thenReturn(Optional.of(key));
        when(limits.checkUser(OWNER, OPERATOR)).thenReturn(Result.ok());
        when(apiKeys.revoke(OWNER, key.getId())).thenReturn(Result.ok());

        assertThat(useCase.revoke(key.getId(), OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(limits, apiKeys);
        order.verify(limits).checkUser(OWNER, OPERATOR);
        order.verify(apiKeys).revoke(OWNER, key.getId());
    }

    @Test
    @DisplayName("revokes nothing when the operator may not act on the owner")
    void limits() {
        when(repository.findById(key.getId())).thenReturn(Optional.of(key));
        when(limits.checkUser(OWNER, OPERATOR)).thenReturn(Result.forbidden("no"));

        assertThat(useCase.revoke(key.getId(), OPERATOR).getStatus()).isEqualTo(403);

        verifyNoInteractions(apiKeys);
    }

    @Test
    @DisplayName("does not find a key that does not exist")
    void unknown() {
        when(repository.findById(key.getId())).thenReturn(Optional.empty());

        assertThat(useCase.revoke(key.getId(), OPERATOR))
                .returns(404, Result::getStatus)
                .returns("API key not found", Result::getError);

        verifyNoInteractions(limits, apiKeys);
    }

    @Test
    @DisplayName("lists the keys that match the filter")
    void lists() {
        ApiKeyFilterDTO filter = new ApiKeyFilterDTO();
        Page<ApiKeyEntity> page = Page.of(List.of(key), 1, 0, 10);
        when(repository.findAll(filter)).thenReturn(page);

        assertThat(useCase.find(filter)).isSameAs(page);
    }
}
