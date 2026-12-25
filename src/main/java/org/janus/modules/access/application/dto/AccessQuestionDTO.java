package org.janus.modules.access.application.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.janus.modules.access.domain.AccessQuestion;
import org.janus.modules.access.domain.Match;

import java.util.Map;
import java.util.Set;

/**
 * @param unknown what nobody understands. An answer to half of a question would let somebody in
 */
public record AccessQuestionDTO(
        @Size(max = 100) Set<@NotBlank String> roles,
        @Size(max = 100) Set<@NotBlank String> permissions,
        Match match,
        @Schema(hidden = true)
        @JsonAnySetter
        @Size(max = 0, message = "has a name that does not exist")
        Map<String, Object> unknown
) {

    @AssertTrue(message = "ask for one role or permission at least")
    @Schema(hidden = true)
    public boolean isQuestion() {
        return roles != null && !roles.isEmpty() || permissions != null && !permissions.isEmpty();
    }

    public AccessQuestion toQuestion() {
        return new AccessQuestion(roles, permissions, match);
    }
}
