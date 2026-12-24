package org.janus.modules.keys.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.event.SigningKeyEvent;
import org.janus.modules.keys.domain.key.SigningKey;
import org.janus.modules.keys.port.out.SigningKeyRepository;
import org.janus.shared.infrastructure.properties.SigningKeyProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Keeps the keys of the application at hand, so that tokens are signed and verified without asking the database.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class KeyRing {

    private static final Duration UNKNOWN_KEY_INTERVAL = Duration.ofSeconds(5);

    private final SigningKeyRepository repository;
    private final SigningKeyCodec codec;
    private final SigningKeyProperties properties;
    private final Clock clock;

    private volatile Snapshot snapshot;

    private record Snapshot(List<SigningKey> keys, Instant loadedAt) {
    }

    /**
     * @return the key that signs now
     */
    public SigningKey current() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return published().stream()
                .filter(key -> key.signsAt(now))
                .max(Comparator.comparing(SigningKey::activeFrom))
                .orElseThrow(() -> new IllegalStateException("There is no key to sign tokens with"));
    }

    /**
     * @return the key that verifies a token, if it is one of ours and still does
     */
    public Optional<SigningKey> find(String kid) {
        return find(kid, properties.refreshInterval()).or(() -> find(kid, UNKNOWN_KEY_INTERVAL));
    }

    /**
     * @return the key with this id, also when another one took its place long ago. A revoked one does not count,
     * because somebody else may have it
     */
    public Optional<SigningKey> findOfAnyAge(String kid) {
        return find(kid).or(() -> repository.findByKid(kid)
                .filter(key -> key.getRevokedAt() == null)
                .map(codec::read));
    }

    private Optional<SigningKey> find(String kid, Duration maximumAge) {
        return keys(maximumAge).stream().filter(key -> key.kid().equals(kid)).findFirst();
    }

    /**
     * @return the keys that verify tokens, in the order that they start to sign
     */
    public List<SigningKey> published() {
        return keys(properties.refreshInterval());
    }

    void onChange(@Observes(during = TransactionPhase.AFTER_SUCCESS) SigningKeyEvent event) {
        snapshot = null;
    }

    private List<SigningKey> keys(Duration maximumAge) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return load(maximumAge).keys().stream().filter(key -> key.verifiesAt(now)).toList();
    }

    private Snapshot load(Duration maximumAge) {
        Snapshot present = snapshot;
        if (isFresh(present, maximumAge)) {
            return present;
        }
        synchronized (this) {
            if (!isFresh(snapshot, maximumAge)) {
                snapshot = new Snapshot(repository.findPublished().stream().map(codec::read).toList(), clock.instant());
            }
            return snapshot;
        }
    }

    private boolean isFresh(Snapshot candidate, Duration maximumAge) {
        return candidate != null && candidate.loadedAt().plus(maximumAge).isAfter(clock.instant());
    }
}
