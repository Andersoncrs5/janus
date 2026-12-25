package org.janus.modules.reliability.application.service.command;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.util.List;

/**
 * Reads the messages of applications, which may be anything.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CommandReader {

    private static final String PREFIX = "org.janus.";

    private final JsonCodec json;
    private final Validator validator;

    /**
     * What Janus needs of a CloudEvent.
     */
    record CloudEvent(
            @NotNull @Pattern(regexp = "1\\.0", message = "must be 1.0") String specversion,
            @NotBlank @Size(max = 200) String id,
            @NotBlank @Size(max = 500) String source,
            @NotNull @Size(max = 100)
            @Pattern(regexp = "org\\.janus\\..+", message = "must start with org.janus.") String type,
            @NotNull ObjectNode data
    ) {
    }

    public Result<Command> read(@Nullable String message) {
        CloudEvent event = json.tryRead(message, CloudEvent.class).orElse(null);
        if (event == null) {
            return Result.badRequest("The message is no CloudEvent in JSON");
        }
        List<FieldError> errors = Refusals.errorsOf(validator.validate(event));
        if (!errors.isEmpty()) {
            return Result.invalid("The message is no CloudEvent for Janus", errors);
        }
        return Result.ok(new Command(event.id(), event.source(), event.type().substring(PREFIX.length()),
                json.write(event.data())));
    }
}
