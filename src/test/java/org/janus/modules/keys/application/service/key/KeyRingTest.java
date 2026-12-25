package org.janus.modules.keys.application.service.key;

import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.domain.event.SigningKeyCreated;
import org.janus.modules.keys.domain.key.SigningKey;
import org.janus.modules.keys.port.out.SigningKeyRepository;
import org.janus.shared.infrastructure.properties.SigningKeyProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("KeyRing")
class KeyRingTest {

    private static final SigningKeyEntity OLD = KeySamples.quickCodec().generate(at(Duration.ofDays(-90)));
    private static final SigningKeyEntity NEW = KeySamples.quickCodec().generate(at(Duration.ofHours(1)));

    @Mock
    SigningKeyRepository repository;

    TestClock clock = new TestClock();
    KeyRing ring;

    private static OffsetDateTime at(Duration sinceStart) {
        return OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC).plus(sinceStart);
    }

    @BeforeEach
    void setUp() {
        ring = new KeyRing(repository, KeySamples.quickCodec(), KeySamples.properties(), clock);
        OLD.setExpiresAt(null);
        lenient().when(repository.findPublished()).thenReturn(List.of(OLD));
    }

    @Test
    @DisplayName("signs with the newest key that already started, without asking the database again")
    void switchesByItself() {
        when(repository.findPublished()).thenReturn(List.of(OLD, NEW));
        ring = new KeyRing(repository, KeySamples.quickCodec(), refreshingEvery("PT24H"), clock);

        assertThat(ring.current().kid()).isEqualTo(OLD.getKid());
        assertThat(ring.published()).extracting(SigningKey::kid).containsExactly(OLD.getKid(), NEW.getKid());

        clock.advance(Duration.ofHours(1));
        assertThat(ring.current().kid()).isEqualTo(NEW.getKid());
        verify(repository, times(1)).findPublished();
    }

    private static SigningKeyProperties refreshingEvery(String interval) {
        return ConfigMappings.of(SigningKeyProperties.class,
                Map.of("janus.security.signing-keys.refresh-interval", interval));
    }

    @Test
    @DisplayName("looks for changes of other nodes after the interval")
    void reloads() {
        ring.current();
        clock.advance(Duration.ofSeconds(59));
        ring.current();
        verify(repository, times(1)).findPublished();

        clock.advance(Duration.ofSeconds(1));
        ring.current();
        verify(repository, times(2)).findPublished();
    }

    @Test
    @DisplayName("looks for a key that it does not know, but not at the pace of whoever invents keys")
    void unknownKey() {
        assertThat(ring.find("unknown")).isEmpty();
        assertThat(ring.find("unknown")).isEmpty();
        verify(repository, times(1)).findPublished();

        when(repository.findPublished()).thenReturn(List.of(OLD, NEW));
        clock.advance(Duration.ofSeconds(5));
        assertThat(ring.find(NEW.getKid())).map(SigningKey::kid).contains(NEW.getKid());
        verify(repository, times(2)).findPublished();
    }

    @Test
    @DisplayName("forgets everything when the keys change")
    void changes() {
        ring.current();
        ring.onChange(new SigningKeyCreated("another"));
        ring.current();

        verify(repository, times(2)).findPublished();
    }

    @Test
    @DisplayName("stops accepting a key at the moment it expires")
    void expires() {
        OLD.setExpiresAt(at(Duration.ofSeconds(30)));
        assertThat(ring.find(OLD.getKid())).isPresent();

        clock.advance(Duration.ofSeconds(30));
        assertThat(ring.find(OLD.getKid())).isEmpty();
        assertThat(ring.published()).isEmpty();
    }

    @Test
    @DisplayName("still knows a key that another one replaced long ago, unless it was revoked")
    void keysOfAnyAge() {
        SigningKeyEntity replaced = KeySamples.quickCodec().generate(at(Duration.ofDays(-400)));
        replaced.setExpiresAt(at(Duration.ofDays(-300)));
        when(repository.findByKid(replaced.getKid())).thenReturn(Optional.of(replaced));

        assertThat(ring.findOfAnyAge(OLD.getKid())).map(SigningKey::kid).contains(OLD.getKid());
        assertThat(ring.find(replaced.getKid())).isEmpty();
        assertThat(ring.findOfAnyAge(replaced.getKid())).map(SigningKey::kid).contains(replaced.getKid());

        replaced.setRevokedAt(at(Duration.ofDays(-1)));
        assertThat(ring.findOfAnyAge(replaced.getKid())).isEmpty();
        assertThat(ring.findOfAnyAge("unknown")).isEmpty();
    }

    @Test
    @DisplayName("says that there is no key to sign with")
    void withoutKeys() {
        when(repository.findPublished()).thenReturn(List.of(NEW));

        assertThatThrownBy(() -> ring.current())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("There is no key to sign tokens with");
    }
}
