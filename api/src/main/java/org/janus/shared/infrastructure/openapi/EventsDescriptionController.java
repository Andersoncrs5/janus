package org.janus.shared.infrastructure.openapi;

import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.shared.infrastructure.properties.ApiDocsProperties;

import java.io.InputStream;

/**
 * Gives other systems the contract of the messages in Kafka, as this version of Janus has it. They can check messages
 * with its JSON Schemas, or make code from them.
 */
@Path("/asyncapi.yaml")
@Tag(name = "Outbox")
@RequiredArgsConstructor
public class EventsDescriptionController {

    private final ApiDocsProperties properties;

    @GET
    @PermitAll
    @Produces("application/yaml")
    @Operation(summary = "Get the contract of the messages in Kafka", description = "In AsyncAPI, with the JSON Schema of "
            + "each event, notification and command.")
    @APIResponse(responseCode = "200", description = "The contract",
            content = @Content(mediaType = "application/yaml", schema = @Schema(type = SchemaType.STRING)))
    public InputStream show() {
        if (!properties.enabled()) {
            throw new NotFoundException();
        }
        return EventsDescriptionController.class.getResourceAsStream("/META-INF/asyncapi.yaml");
    }
}
