package org.janus.modules.access.application.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.janus.modules.access.domain.AccessQuestion;
import org.janus.modules.access.domain.Match;

import java.util.Set;

public record AccessQuestionDTO(
        @Size(max = 100) Set<@NotBlank @Size(max = 150) String> roles,
        @Size(max = 100) Set<@NotBlank @Size(max = 150) String> permissions,
        Match match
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
