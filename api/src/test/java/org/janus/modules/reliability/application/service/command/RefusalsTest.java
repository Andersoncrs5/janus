package org.janus.modules.reliability.application.service.command;

import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Refusals")
class RefusalsTest {

    @Test
    @DisplayName("tell a program the code of a refusal, and a person what was wrong")
    void explain() {
        assertThat(Refusals.codeOf(Result.conflict("Taken").withCode("taken"))).isEqualTo("taken");
        assertThat(Refusals.codeOf(Result.notFound("Gone"))).isEqualTo("not_found");
        assertThat(Refusals.reasonOf(Result.notFound("Gone"))).isEqualTo("Gone");
        assertThat(Refusals.reasonOf(Result.invalid("Invalid", List.of(
                new FieldError("email", "must be an e-mail"), new FieldError("name", "must not be blank")))))
                .isEqualTo("Invalid: email must be an e-mail, name must not be blank");
    }
}
