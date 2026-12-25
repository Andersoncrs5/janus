package org.janus.modules.oauth.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.domain.logout.ApplicationLogin;
import org.janus.modules.oauth.domain.logout.LogoutNotice;
import org.janus.modules.oauth.port.out.LogoutNoticeRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("LogoutNoticeRepositoryJdbc")
class LogoutNoticeRepositoryJdbcTest extends BaseTest {

    private static final OffsetDateTime NOW = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    private static final OffsetDateTime CLAIMED_UNTIL = NOW.plusMinutes(1);

    @Inject
    LogoutNoticeRepository repository;

    private LogoutNotice waiting(@Nullable UUID sessionId, OffsetDateTime nextAttemptAt, OffsetDateTime expiresAt) {
        UUID clientId = oauthClients.insert(OAuthClientSamples.webApp().build()).getId();
        LogoutNotice notice = new LogoutNotice(UUID.randomUUID(),
                new ApplicationLogin(clientId, UUID.randomUUID(), sessionId), 0, NOW, nextAttemptAt, expiresAt,
                "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01");
        repository.insert(notice);
        return notice;
    }

    private static LogoutNotice claimed(LogoutNotice notice) {
        return notice.toBuilder().attempts(1).nextAttemptAt(CLAIMED_UNTIL).build();
    }

    @Test
    @DisplayName("gives the notices that wait, but not more than somebody can take")
    void claims() {
        LogoutNotice third = waiting(UUID.randomUUID(), NOW.minusSeconds(1), NOW.plusDays(1));
        LogoutNotice first = waiting(UUID.randomUUID(), NOW.minusSeconds(3), NOW.plusDays(1));
        LogoutNotice second = waiting(null, NOW.minusSeconds(2), NOW.plusDays(1));
        waiting(null, NOW.plusSeconds(1), NOW.plusDays(1));
        waiting(null, NOW.minusDays(1), NOW);

        assertThat(repository.claim(NOW, CLAIMED_UNTIL, 2))
                .containsExactlyInAnyOrder(claimed(first), claimed(second));
        assertThat(repository.claim(NOW, CLAIMED_UNTIL, 2)).containsExactly(claimed(third));
        assertThat(repository.claim(NOW, CLAIMED_UNTIL, 2)).isEmpty();
    }

    @Test
    @DisplayName("postpones a notice, and forgets another one")
    void postponesAndDeletes() {
        LogoutNotice postponed = waiting(null, NOW, NOW.plusDays(1));
        LogoutNotice deleted = waiting(null, NOW, NOW.plusDays(1));

        repository.postpone(postponed.id(), NOW.plusSeconds(30));
        repository.delete(deleted.id());

        assertThat(repository.claim(NOW, CLAIMED_UNTIL, 9)).isEmpty();
        assertThat(repository.claim(NOW.plusSeconds(30), CLAIMED_UNTIL, 9)).containsExactly(claimed(postponed));
    }
}
