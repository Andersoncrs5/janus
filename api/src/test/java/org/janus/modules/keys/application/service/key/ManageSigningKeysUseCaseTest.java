package org.janus.modules.keys.application.service.key;

import jakarta.enterprise.event.Event;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.domain.event.SigningKeyCreated;
import org.janus.modules.keys.domain.event.SigningKeyRevoked;
import org.janus.modules.keys.port.out.SigningKeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageSigningKeysUseCase")
class ManageSigningKeysUseCaseTest {

    private static final String LOCK = "janus.signing-keys";

    @Mock
    AdvisoryLock lock;

    @Mock
    SigningKeyRepository repository;

    @Mock
    Event<DomainEvent> events;

    @Captor
    ArgumentCaptor<SigningKeyEntity> stored;

    TestClock clock = new TestClock();
    ManageSigningKeysUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ManageSigningKeysUseCase(
                lock, repository, KeySamples.quickCodec(), KeySamples.properties(), events, clock);
        lenient().when(repository.insert(any())).then(returnsFirstArg());
        lenient().when(repository.save(any())).then(returnsFirstArg());
    }

    private SigningKeyEntity key(Duration sinceNow) {
        SigningKeyEntity key = KeySamples.quickCodec().generate(clock.now().plus(sinceNow));
        key.setId(UUID.randomUUID());
        return key;
    }

    @Nested
    @DisplayName("ensure")
    class Ensure {

        @Test
        @DisplayName("creates the first key, one node at a time")
        void createsFirst() {
            when(repository.findPublished()).thenReturn(List.of());

            useCase.ensure();

            InOrder order = inOrder(lock, repository, events);
            order.verify(lock).acquire(LOCK);
            order.verify(repository).findPublished();
            order.verify(repository).insert(stored.capture());
            order.verify(events).fire(new SigningKeyCreated(stored.getValue().getKid()));

            assertThat(stored.getValue().getActiveFrom()).isEqualTo(clock.now());
        }

        @Test
        @DisplayName("keeps the key that is already signing")
        void keepsExisting() {
            when(repository.findPublished()).thenReturn(List.of(key(Duration.ofDays(-1))));

            useCase.ensure();

            verify(repository, never()).insert(any());
            verifyNoInteractions(events);
        }

        @Test
        @DisplayName("stops the start when the existing keys cannot be read")
        void unreadableKeys() {
            SigningKeyEntity key = key(Duration.ofDays(-1));
            key.setPrivateKey("v1.other.AAAA");
            when(repository.findPublished()).thenReturn(List.of(key));

            assertThatThrownBy(() -> useCase.ensure()).hasMessageContaining("is JANUS_ENCRYPTION_KEY the same?");
        }
    }

    @Nested
    @DisplayName("rotate")
    class Rotate {

        @Test
        @DisplayName("publishes the new key a day before it signs and keeps the old one until its tokens expire")
        void rotates() {
            when(repository.findPublished()).thenReturn(List.of(key(Duration.ofDays(-90))));

            Result<SigningKeyEntity> result = useCase.rotate();

            assertThat(result.getStatus()).isEqualTo(201);
            InOrder order = inOrder(lock, repository);
            order.verify(lock).acquire(LOCK);
            order.verify(repository).insert(stored.capture());
            order.verify(repository).expireOthers(stored.getValue().getKid(), clock.now().plusDays(2));
            verify(events).fire(new SigningKeyCreated(stored.getValue().getKid()));
            assertThat(stored.getValue().getActiveFrom()).isEqualTo(clock.now().plusDays(1));
        }

        @Test
        @DisplayName("does not start another one while a new key waits for its time")
        void alreadyRotating() {
            when(repository.findPublished())
                    .thenReturn(List.of(key(Duration.ofDays(-90)), key(Duration.ofHours(3))));

            Result<SigningKeyEntity> result = useCase.rotate();

            assertThat(result.getStatus()).isEqualTo(409);
            assertThat(result.getError())
                    .isEqualTo("There is already a new key, which starts to sign at 2030-01-01T03:00Z");
            verify(repository, never()).insert(any());
        }
    }

    @Nested
    @DisplayName("rotate when it is time")
    class RotateWhenDue {

        @Test
        @DisplayName("replaces a key that signs for longer than it should, one node at a time")
        void old() {
            when(repository.findPublished()).thenReturn(List.of(key(Duration.ofDays(-91))));

            assertThat(useCase.rotateWhenDue()).isTrue();

            InOrder order = inOrder(lock, repository);
            order.verify(lock).acquire(LOCK);
            order.verify(repository).findPublished();
            order.verify(repository).insert(stored.capture());
            assertThat(stored.getValue().getActiveFrom()).isEqualTo(clock.now().plusDays(1));
        }

        static Stream<Arguments> recent() {
            return Stream.of(
                    argumentSet("the key is still young", List.of(Duration.ofDays(-89))),
                    argumentSet("the next key waits for its time", List.of(Duration.ofDays(-91), Duration.ofHours(3))),
                    argumentSet("the last key is still published", List.of(Duration.ofDays(-91), Duration.ofHours(-3))));
        }

        @ParameterizedTest
        @MethodSource("recent")
        @DisplayName("does nothing before that")
        void recent(List<Duration> ages) {
            when(repository.findPublished())
                    .thenReturn(ages.stream().map(ManageSigningKeysUseCaseTest.this::key).toList());

            assertThat(useCase.rotateWhenDue()).isFalse();

            verify(repository, never()).insert(any());
        }

        @Test
        @DisplayName("never happens where the operators prefer to do it themselves")
        void turnedOff() {
            useCase = new ManageSigningKeysUseCase(lock, repository, KeySamples.quickCodec(),
                    KeySamples.properties(Map.of("janus.security.signing-keys.rotate-every", "")), events, clock);

            assertThat(useCase.rotateWhenDue()).isFalse();

            verifyNoInteractions(repository);
        }
    }

    @Nested
    @DisplayName("revoke")
    class Revoke {

        @Test
        @DisplayName("puts a new key to work at once when the revoked one was the only one signing")
        void replaces() {
            SigningKeyEntity compromised = key(Duration.ofDays(-1));
            when(repository.findByKidForUpdate(compromised.getKid())).thenReturn(Optional.of(compromised));
            when(repository.findPublished()).thenReturn(List.of());

            assertThat(useCase.revoke(compromised.getKid()).isSuccess()).isTrue();

            InOrder order = inOrder(lock, repository, events);
            order.verify(lock).acquire(LOCK);
            order.verify(repository).save(stored.capture());
            order.verify(events).fire(new SigningKeyRevoked(compromised.getKid()));
            order.verify(repository).insert(stored.capture());
            order.verify(events).fire(new SigningKeyCreated(stored.getValue().getKid()));
            assertThat(stored.getAllValues().getFirst().getRevokedAt()).isEqualTo(clock.now());
            assertThat(stored.getAllValues().getLast().getActiveFrom()).isEqualTo(clock.now());
        }

        @Test
        @DisplayName("needs no new key when another one signs")
        void keepsOthers() {
            SigningKeyEntity retired = key(Duration.ofDays(-90));
            when(repository.findByKidForUpdate(retired.getKid())).thenReturn(Optional.of(retired));
            when(repository.findPublished()).thenReturn(List.of(key(Duration.ofDays(-1))));

            assertThat(useCase.revoke(retired.getKid()).isSuccess()).isTrue();

            verify(repository, never()).insert(any());
            verify(events).fire(new SigningKeyRevoked(retired.getKid()));
        }

        @Test
        @DisplayName("does nothing to a key that is already revoked")
        void alreadyRevoked() {
            SigningKeyEntity revoked = key(Duration.ofDays(-1));
            revoked.setRevokedAt(clock.now().minusHours(1));
            when(repository.findByKidForUpdate(revoked.getKid())).thenReturn(Optional.of(revoked));

            assertThat(useCase.revoke(revoked.getKid()).getStatus()).isEqualTo(409);
            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("is not found when there is no such key")
        void unknown() {
            when(repository.findByKidForUpdate("unknown")).thenReturn(Optional.empty());

            assertThat(useCase.revoke("unknown").getStatus()).isEqualTo(404);
            verifyNoInteractions(events);
        }
    }
}
