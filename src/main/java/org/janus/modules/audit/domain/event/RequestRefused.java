package org.janus.modules.audit.domain.event;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.annotation.Nullable;
import org.janus.shared.domain.event.Refusal;

/**
 * A user who is known did not get something.
 *
 * @param path       without the query, which may have personal data
 * @param permission what the endpoint asks for, {@code null} when it asks for none
 * @param reason     code of the answer
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RequestRefused(String method, String path, @Nullable String permission, @Nullable String reason)
        implements Refusal {

    @Override
    public String type() {
        return "request.refused";
    }

    @Override
    public String subject() {
        return null;
    }
}
