package org.janus.modules.sso.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.sso.domain.session.BrowserSession;
import org.janus.modules.sso.port.out.BrowserSessionRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("BrowserSessionRepositoryJdbc")
class BrowserSessionRepositoryJdbcTest extends BaseTest {

    @Inject
    BrowserSessionRepository repository;

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T00:00:00Z");

    private BrowserSession browser(boolean staysLoggedIn) {
        SessionEntity session = initSession(initUser().getId());
        return new BrowserSession(session.getUserId(), session.getId(), staysLoggedIn, NOW);
    }

    @Test
    @DisplayName("finds the session of a browser until it is deleted")
    void finds() {
        BrowserSession one = browser(true);
        BrowserSession another = browser(false);
        repository.insert("one", one);
        repository.insert("another", another);

        assertThat(repository.find("one")).contains(one);
        assertThat(repository.find("another")).contains(another);
        assertThat(repository.find("unknown")).isEmpty();

        assertThat(repository.delete("one")).contains(one);
        assertThat(repository.delete("one")).isEmpty();
        assertThat(repository.find("one")).isEmpty();
        assertThat(repository.find("another")).contains(another);
    }

    @Test
    @DisplayName("remembers when a browser was used")
    void uses() {
        BrowserSession browser = browser(true);
        repository.insert("hash", browser);

        repository.use("hash", NOW.plusHours(1));

        assertThat(repository.find("hash").orElseThrow().lastUsedAt()).isEqualTo(NOW.plusHours(1));
    }

    @Test
    @DisplayName("forgets the browsers of a session that is deleted")
    void deletedSession() {
        BrowserSession browser = browser(true);
        repository.insert("hash", browser);

        sessionRepository.deleteForceById(browser.sessionId());

        assertThat(repository.find("hash")).isEmpty();
    }
}
