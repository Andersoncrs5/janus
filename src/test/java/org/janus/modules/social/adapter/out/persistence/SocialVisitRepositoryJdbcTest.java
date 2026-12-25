package org.janus.modules.social.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.social.domain.visit.Errand;
import org.janus.modules.social.domain.visit.SocialVisit;
import org.janus.modules.social.port.out.SocialVisitRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("SocialVisitRepositoryJdbc")
class SocialVisitRepositoryJdbcTest extends BaseTest {

    @Inject
    SocialVisitRepository repository;

    private final OffsetDateTime now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);

    private SocialVisit visit(UUID linkTo) {
        return new SocialVisit("google", "browser", "nonce", "verifier", new Errand("/account?a=b", true, linkTo));
    }

    @Test
    @DisplayName("gives a visit back once")
    void once() {
        SocialVisit login = visit(null);
        SocialVisit link = visit(initUser().getId());
        repository.insert("state-1", login, now.plusMinutes(10));
        repository.insert("state-2", link, now.plusMinutes(10));

        assertThat(repository.take("state-1", now)).contains(login);
        assertThat(repository.take("state-2", now)).contains(link);
        assertThat(repository.take("state-1", now)).isEmpty();
        assertThat(repository.take("another", now)).isEmpty();
    }

    @Test
    @DisplayName("does not give back what took too long")
    void late() {
        repository.insert("state", visit(null), now.plusMinutes(10));

        assertThat(repository.take("state", now.plusMinutes(10))).isEmpty();
    }
}
