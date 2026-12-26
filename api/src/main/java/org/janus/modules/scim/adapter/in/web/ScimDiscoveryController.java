package org.janus.modules.scim.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.scim.application.dto.ResourceSearchDTO;
import org.janus.modules.scim.domain.schema.ResourceSchema;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.infrastructure.properties.PublicAddress;
import org.janus.shared.infrastructure.web.Responses;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * How a system finds out what Janus understands, before it has a key (RFC 7644, section 4).
 */
@Tag(name = "SCIM")
@Path(Scim.PATH)
@Produces({Scim.JSON, MediaType.APPLICATION_JSON})
@RequiredArgsConstructor
public class ScimDiscoveryController {

    private static final String SETTINGS = "ServiceProviderConfig";
    private static final String TYPES = "ResourceTypes";
    private static final String SCHEMAS = "Schemas";

    private final PublicAddress address;

    @GET
    @Path("/" + SETTINGS)
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Find out which parts of SCIM work here")
    @APIResponse(responseCode = "200", description = "What works",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = "ScimSettings")))
    public Response settings() {
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put(Scim.SCHEMAS, List.of(Scim.SETTINGS));
        settings.put("documentationUri", address.of("/docs"));
        settings.put("patch", supported(true));
        settings.put("bulk", Map.of("supported", false, "maxOperations", 0, "maxPayloadSize", 0));
        settings.put("filter", Map.of("supported", true, "maxResults", ResourceSearchDTO.MAX_COUNT));
        settings.put("changePassword", supported(true));
        settings.put("sort", supported(true));
        settings.put("etag", supported(true));
        settings.put("authenticationSchemes", List.of(Map.of(
                "type", "oauthbearertoken",
                "name", "Bearer token",
                "description", "An API key, or the access token of an application",
                "specUri", "https://www.rfc-editor.org/info/rfc6750",
                "primary", true)));
        settings.put("meta", Scim.meta(SETTINGS, locationOf(SETTINGS)));
        return Response.ok(settings).build();
    }

    private static Map<String, Object> supported(boolean supported) {
        return Map.of("supported", supported);
    }

    private String locationOf(String path) {
        return address.of(Scim.PATH + "/" + path);
    }

    @GET
    @Path("/" + TYPES)
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Find out which kinds of resources there are")
    @APIResponse(responseCode = "200", description = "All kinds",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = "ScimList")))
    public Response types() {
        return listOf(ResourceType.values(), this::describe);
    }

    private static <T> Response listOf(T[] items, Function<T, Map<String, Object>> describe) {
        return Response.ok(Scim.list(items.length, 1, Arrays.stream(items).map(describe).toList())).build();
    }

    private Map<String, Object> describe(ResourceType type) {
        Map<String, Object> description = new LinkedHashMap<>();
        description.put(Scim.SCHEMAS, List.of(Scim.RESOURCE_TYPE));
        description.put("id", type.getName());
        description.put("name", type.getName());
        description.put("description", type.getDescription());
        description.put("endpoint", "/" + type.getPath());
        description.put("schema", type.getSchema().id());
        description.put("meta", Scim.meta("ResourceType", locationOf(TYPES + "/" + type.getName())));
        return description;
    }

    @GET
    @Path("/" + TYPES + "/{name}")
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Find out about one kind of resources")
    @APIResponse(responseCode = "200", description = "The kind",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = "ScimDescription")))
    @APIResponse(responseCode = "404", description = "There is no such kind")
    public Response type(@PathParam("name") String name) {
        return one(type -> type.getName().equals(name), this::describe);
    }

    private static Response one(Predicate<ResourceType> wanted, Function<ResourceType, Map<String, Object>> describe) {
        return Arrays.stream(ResourceType.values()).filter(wanted).findFirst()
                .map(type -> Response.ok(describe.apply(type)).build())
                .orElseGet(() -> Responses.problem(404, "The resource does not exist"));
    }

    @GET
    @Path("/" + SCHEMAS)
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Find out which attributes the resources have")
    @APIResponse(responseCode = "200", description = "The attributes of all kinds",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = "ScimList")))
    public Response schemas() {
        return listOf(ResourceType.values(), this::describeSchema);
    }

    private Map<String, Object> describeSchema(ResourceType type) {
        ResourceSchema schema = type.getSchema();
        Map<String, Object> description = new LinkedHashMap<>();
        description.put(Scim.SCHEMAS, List.of(Scim.SCHEMA));
        description.put("id", schema.id());
        description.put("name", schema.name());
        description.put("description", schema.description());
        description.put("attributes", schema.attributes().stream().map(AttributeRenderer::render).toList());
        description.put("meta", Scim.meta("Schema", locationOf(SCHEMAS + "/" + schema.id())));
        return description;
    }

    @GET
    @Path("/" + SCHEMAS + "/{id}")
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Find out which attributes one kind of resources has")
    @APIResponse(responseCode = "200", description = "The attributes",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = "ScimDescription")))
    @APIResponse(responseCode = "404", description = "There is no such schema")
    public Response schema(@PathParam("id") String id) {
        return one(type -> type.getSchema().id().equals(id), this::describeSchema);
    }
}
