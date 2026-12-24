package org.janus.modules.authentication.domain.event;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.annotation.Nullable;
import org.janus.shared.domain.event.Refusal;

import java.util.UUID;

/**
 * @param userId whose account it was, {@code null} when nobody knows
 * @param reason code of the answer
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LoginRefused(@Nullable UUID userId, String reason) implements Refusal {

    @Override
    public String type() {
        return "login.refused";
    }

    @Override
    public String subject() {
        return userId == null ? null : userId.toString();
    }
}
