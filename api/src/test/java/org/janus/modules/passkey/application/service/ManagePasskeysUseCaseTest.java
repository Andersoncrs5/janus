package org.janus.modules.passkey.application.service;

import jakarta.enterprise.event.Event;
import org.janus.modules.passkey.PasskeySamples;
import org.janus.modules.passkey.application.dto.PasskeyDTO;
import org.janus.modules.passkey.application.dto.UserPasskeysDTO;
import org.janus.modules.passkey.domain.ceremony.RelyingParty;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.domain.event.PasskeyRemoved;
import org.janus.modules.passkey.port.out.PasskeyRepository;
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
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManagePasskeysUseCase")
class ManagePasskeysUseCaseTest {

    private static final UUID USER = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff");

    @Mock
    PasskeyRepository repository;

    @Spy
    RelyingParty relyingParty = PasskeySamples.relyingParty("https://id.janus.org");

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ManagePasskeysUseCase useCase;

    @Captor
    ArgumentCaptor<PasskeyEntity> saved;

    private static PasskeyEntity passkeyOf(UUID userId) {
        return PasskeyEntity.builder().id(UUID.randomUUID()).userId(userId).name("phone").build();
    }

    private PasskeyEntity stored(UUID userId) {
        PasskeyEntity passkey = passkeyOf(userId);
        when(repository.findByIdForUpdate(passkey.getId())).thenReturn(Optional.of(passkey));
        return passkey;
    }

    @Test
    @DisplayName("tells what a page needs to know to clean the old ones from the authenticators")
    void finds() {
        PasskeyEntity passkey = passkeyOf(USER);
        when(repository.findByUserId(USER)).thenReturn(List.of(passkey));

        assertThat(useCase.find(USER)).isEqualTo(
                new UserPasskeysDTO("id.janus.org", "ABEiM0RVZneImaq7zN3u_w", List.of(PasskeyDTO.of(passkey))));
    }

    @Test
    @DisplayName("changes the name")
    void renames() {
        PasskeyEntity passkey = stored(USER);
        when(repository.save(any())).then(returnsFirstArg());

        assertThat(useCase.rename(USER, passkey.getId(), " Work laptop ").getData()).isSameAs(passkey);

        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Work laptop");
    }

    @Test
    @DisplayName("removes it for good and tells the others")
    void removes() {
        PasskeyEntity passkey = stored(USER);

        assertThat(useCase.remove(USER, passkey.getId()).isSuccess()).isTrue();

        InOrder order = inOrder(repository, events);
        order.verify(repository).deleteForceById(passkey.getId());
        order.verify(events).fire(new PasskeyRemoved(USER, passkey.getId()));
    }

    @Test
    @DisplayName("does not tell that somebody else has it")
    void ofSomebodyElse() {
        UUID id = stored(UUID.randomUUID()).getId();

        assertThat(useCase.rename(USER, id, "mine")).returns(404, Result::getStatus);
        assertThat(useCase.remove(USER, id)).returns(404, Result::getStatus);
        assertThat(useCase.remove(USER, UUID.randomUUID())).returns(404, Result::getStatus);

        verify(repository, never()).save(any());
        verify(repository, never()).deleteForceById(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("removes all of them without a word for each one, because something bigger happened to the user")
    void removesAll() {
        useCase.removeAll(USER);

        verify(repository).deleteByUserId(USER);
        verifyNoInteractions(events);
    }
}
