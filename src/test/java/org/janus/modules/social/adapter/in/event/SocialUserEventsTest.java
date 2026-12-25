package org.janus.modules.social.adapter.in.event;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.port.out.SocialLoginRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
@DisplayName("Social logins of a user who is gone")
class SocialUserEventsTest extends BaseTest {

    @Inject
    SocialLoginRepository repository;

    @Inject
    Event<DomainEvent> events;

    @Test
    @DisplayName("are free for another account")
    void deleted() {
        UUID user = initUser().getId();
        repository.insert(SocialLoginEntity.builder()
                .userId(user).provider("google").subject("1").label("ana@example.org").build());

        events.fire(new UserDeleted(user));

        assertThat(repository.findByIdentity("google", "1")).isEmpty();
    }
}
