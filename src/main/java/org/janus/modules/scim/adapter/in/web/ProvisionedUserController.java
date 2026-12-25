package org.janus.modules.scim.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.RequestBody;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.scim.application.dto.ResourceSearchDTO;
import org.janus.modules.scim.application.dto.ShownDTO;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.infrastructure.security.access.RequiresPermission;

import java.util.Map;
import java.util.UUID;

@Tag(name = "SCIM")
@Path(Scim.PATH + "/Users")
@Produces({Scim.JSON, MediaType.APPLICATION_JSON})
@Consumes({Scim.JSON, MediaType.APPLICATION_JSON})
@RequiredArgsConstructor
public class ProvisionedUserController {

    private static final String SCHEMA = "ScimUser";
    private static final String LIST = "ScimUserList";
    private static final String CHANGES = "ScimChanges";
    private static final String UNKNOWN = "There is no such user";
    private static final String TAKEN = "Another user has this name, e-mail or `externalId` (`uniqueness`)";
    private static final String TOO_MUCH = "The user may do more than the account of the key, or is that account";

    private final ResourceEndpoints endpoints;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("provisioning:read")
    @Operation(summary = "Search the users that another system may look after", description =
            "All users are here, because another system may take over one who was here before it.")
    @APIResponse(responseCode = "200", description = "Some of the users, and how many there are",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = LIST)))
    @APIResponse(responseCode = "400", description = "The filter is not one (`invalidFilter`)")
    public Response findAll(@Valid @BeanParam ResourceSearchDTO search, @Valid @BeanParam ShownDTO shown) {
        return endpoints.findAll(ResourceType.USER, search, shown);
    }

    @GET
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("provisioning:read")
    @Operation(summary = "Find a user that another system may look after")
    @APIResponse(responseCode = "200", description = "The user",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "404", description = UNKNOWN)
    public Response find(@PathParam("id") UUID id, @Valid @BeanParam ShownDTO shown) {
        return endpoints.find(ResourceType.USER, id, shown);
    }

    @POST
    @RunOnVirtualThread
    @RequiresPermission("provisioning:write")
    @Operation(summary = "Create a user from another system", description =
            "Without a password, the user gets a link by e-mail to choose one. With `active` false "
            + "nobody may log in, and no e-mail goes out.")
    @RequestBody(content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "201", description = "The new user",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "403", description = TOO_MUCH)
    @APIResponse(responseCode = "409", description = TAKEN)
    public Response create(@Valid @BeanParam ShownDTO shown, @NotNull Map<String, Object> body) {
        return endpoints.create(ResourceType.USER, body, shown);
    }

    @PUT
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("provisioning:write")
    @Operation(summary = "Make a user what another system says", description =
            "What is not in the body goes away, except the name of the account and whether it is "
            + "active.")
    @RequestBody(content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "200", description = "The user as it is now",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "403", description = TOO_MUCH)
    @APIResponse(responseCode = "404", description = UNKNOWN)
    @APIResponse(responseCode = "409", description = TAKEN)
    public Response replace(@PathParam("id") UUID id, @Valid @BeanParam ShownDTO shown,
                            @HeaderParam(HttpHeaders.IF_MATCH) @Size(max = 500) String version,
                            @NotNull Map<String, Object> body) {
        return endpoints.replace(ResourceType.USER, id, version, body, shown);
    }

    @PATCH
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("provisioning:write")
    @Operation(summary = "Change a part of a user", description =
            "`active` false ends all sessions at once, and the user cannot log in until it is true "
            + "again.")
    @RequestBody(content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = CHANGES)))
    @APIResponse(responseCode = "200", description = "The user as it is now",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "400", description =
            "An operation is not one (`invalidSyntax`)\n"
            + "A path leads nowhere (`invalidPath`, `noTarget`)\n"
            + "Nobody may change this attribute (`mutability`)")
    @APIResponse(responseCode = "403", description = TOO_MUCH)
    @APIResponse(responseCode = "404", description = UNKNOWN)
    @APIResponse(responseCode = "409", description = TAKEN)
    public Response patch(@PathParam("id") UUID id, @Valid @BeanParam ShownDTO shown,
                          @HeaderParam(HttpHeaders.IF_MATCH) @Size(max = 500) String version,
                          @NotNull Map<String, Object> body) {
        return endpoints.patch(ResourceType.USER, id, version, body, shown);
    }

    @DELETE
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("provisioning:write")
    @Operation(summary = "Delete a user that another system looks after", description =
            "The account closes. Janus forgets the person after the time in the settings.")
    @APIResponse(responseCode = "204", description = "The user is not here anymore")
    @APIResponse(responseCode = "403", description = TOO_MUCH)
    @APIResponse(responseCode = "404", description = UNKNOWN)
    public Response delete(@PathParam("id") UUID id,
                           @HeaderParam(HttpHeaders.IF_MATCH) @Size(max = 500) String version) {
        return endpoints.delete(ResourceType.USER, id, version);
    }
}
