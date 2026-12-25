package org.janus.modules.social.adapter.in.event;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.identity.domain.event.UserEvent;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.port.out.SocialLoginRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("Social logins of a user who")
class SocialUserEventsTest extends BaseTest {

    @Inject
    SocialLoginRepository repository;

    @Inject
    Event<DomainEvent> events;

    static Stream<Named<Function<UUID, UserEvent>>> happenings() {
        return Stream.of(Named.of("is gone", UserDeleted::new), Named.of("proved to be another", AccountClaimed::new));
    }

    @ParameterizedTest
    @MethodSource("happenings")
    @DisplayName("are free for another account")
    void removed(Function<UUID, UserEvent> happening) {
        UUID user = initUser().getId();
        repository.insert(SocialLoginEntity.builder()
                .userId(user).provider("google").subject("1").label("ana@example.org").build());

        events.fire(happening.apply(user));

        assertThat(repository.findByIdentityForUpdate("google", "1")).isEmpty();
    }
}
