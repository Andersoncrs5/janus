package org.janus.shared.infrastructure.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@Tag("concurrency")
@DisplayName("Changes of the same row at the same time")
class ConcurrentChangesTest extends BaseTest {

    private static final int AT_ONCE = 8;

    private static Map<Integer, Long> statusesOf(Callable<Integer> request) throws InterruptedException {
        try (ExecutorService threads = Executors.newFixedThreadPool(AT_ONCE)) {
            List<Future<Integer>> answers = threads.invokeAll(IntStream.range(0, AT_ONCE).mapToObj(number -> request).toList());
            return answers.stream().map(Future::resultNow).collect(groupingBy(status -> status, counting()));
        }
    }

    @RepeatedTest(5)
    @DisplayName("wait for each other, so that none is lost and none is refused")
    void updates() throws InterruptedException {
        TokenResponse master = loginMasterHTTP();
        RoleDTO role = createRoleHTTTP(master);

        Map<Integer, Long> statuses = statusesOf(() -> as(master)
                .body(Map.of("description", generateRandomString()))
                .when().patch("/v1/role/{id}", role.getId())
                .statusCode());

        assertThat(statuses).containsOnly(Map.entry(200, (long) AT_ONCE));
        assertThat(roleRepository.findById(role.getId())).get()
                .returns((long) AT_ONCE, RoleEntity::getVersion);
    }

    @RepeatedTest(5)
    @DisplayName("delete it once, and tell the others that it is gone")
    void deletes() throws InterruptedException {
        TokenResponse master = loginMasterHTTP();
        RoleDTO role = createRoleHTTTP(master);

        Map<Integer, Long> statuses = statusesOf(() -> as(master).when().delete("/v1/role/{id}", role.getId()).statusCode());

        assertThat(statuses).containsOnly(Map.entry(200, 1L), Map.entry(404, AT_ONCE - 1L));
    }
}
