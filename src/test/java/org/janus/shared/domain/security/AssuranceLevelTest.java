package org.janus.shared.domain.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AssuranceLevel")
class AssuranceLevelTest {

    @Test
    @DisplayName("is found by the name that it has in a token")
    void parse() {
        for (AssuranceLevel level : AssuranceLevel.values()) {
            assertThat(AssuranceLevel.parse(level.getReference())).contains(level);
        }
        assertThat(AssuranceLevel.parse("urn:mace:incommon:iap:silver")).isEmpty();
    }
}
