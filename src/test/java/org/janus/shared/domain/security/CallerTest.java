package org.janus.shared.domain.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Caller")
class CallerTest {

    @Test
    @DisplayName("is the user, or the application when nobody is behind it")
    void id() {
        UUID user = UUID.randomUUID();
        UUID application = UUID.randomUUID();

        assertThat(Caller.builder().type(Caller.Type.SESSION).userId(user).build().id()).isEqualTo(user);
        assertThat(Caller.builder().type(Caller.Type.APPLICATION).applicationId(application).build().id())
                .isEqualTo(application);
    }
}
