package org.janus.shared.infrastructure.persistence.tx;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.Update;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("Two transactions that wait for each other")
class DeadlockTest extends BaseTest {

    @Inject
    Writer writer;

    @Inject
    JdbcExecutor jdbc;

    @ApplicationScoped
    static class Writer {

        @Inject
        JdbcExecutor jdbc;

        /**
         * Only the first attempt of each has to wait for the other one.
         */
        @ResultTransaction
        public Result<Void> describe(UUID first, UUID second, String description, CountDownLatch bothStarted) {
            write(first, description);
            bothStarted.countDown();
            try {
                assertThat(bothStarted.await(5, TimeUnit.SECONDS)).isTrue();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            write(second, description);
            return Result.ok(null);
        }

        private void write(UUID role, String description) {
            jdbc.execute(new Update("roles").set("description", description).where("id", role).toSql());
        }
    }

    @RepeatedTest(5)
    @Tag("concurrency")
    @DisplayName("both end well, because the one that the database gives up runs again")
    void runsAgain() throws Exception {
        UUID one = initRole().getId();
        UUID other = initRole().getId();
        CountDownLatch bothStarted = new CountDownLatch(2);

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<Result<Void>> forth = executor.submit(() -> writer.describe(one, other, "forth", bothStarted));
            Future<Result<Void>> back = executor.submit(() -> writer.describe(other, one, "back", bothStarted));

            assertThat(forth.get(20, TimeUnit.SECONDS).isSuccess()).isTrue();
            assertThat(back.get(20, TimeUnit.SECONDS).isSuccess()).isTrue();
        }

        List<String> descriptions = jdbc.list(new Select("roles").whereIn("id", List.of(one, other)).toSql(),
                rs -> rs.getString("description"));
        assertThat(descriptions).as("the last transaction wrote both").hasSize(2).containsOnly(descriptions.getFirst());
        roleRepository.deleteAllForceById(List.of(one, other));
    }
}
