package org.janus.modules.activity.domain.request;

import org.janus.modules.activity.RequestSamples;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("RequestRecord")
class RequestRecordTest {

    @Test
    @DisplayName("keeps the start of a path that nobody would send")
    void longPath() {
        assertThat(RequestSamples.request().path("/" + "a".repeat(1000)).build().path())
                .isEqualTo("/" + "a".repeat(511));
        assertThat(RequestSamples.request().method("PROPPATCHPROPPATCH").build().method()).isEqualTo("PROPPATCHP");
    }
}
