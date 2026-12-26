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
@Path(Scim.PATH + "/Groups")
@Produces({Scim.JSON, MediaType.APPLICATION_JSON})
@Consumes({Scim.JSON, MediaType.APPLICATION_JSON})
@RequiredArgsConstructor
public class ProvisionedGroupController {

    private static final String SCHEMA = "ScimGroup";
    private static final String LIST = "ScimGroupList";
    private static final String CHANGES = "ScimChanges";
    private static final String UNKNOWN = "There is no such group, or no other system decides about it";
    private static final String TAKEN = "Another group has this name or `externalId` (`uniqueness`)";
    private static final String TOO_MUCH = "The account of the key would be in the group";

    private final ResourceEndpoints endpoints;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("provisioning:read")
    @Operation(summary = "Search the groups that another system may look after", description =
            "Only the ones that somebody gave to another system, with `isProvisioned`, or that came "
            + "from one.")
    @APIResponse(responseCode = "200", description = "Some of the groups, and how many there are",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = LIST)))
    @APIResponse(responseCode = "400", description = "The filter is not one (`invalidFilter`)")
    public Response findAll(@Valid @BeanParam ResourceSearchDTO search, @Valid @BeanParam ShownDTO shown) {
        return endpoints.findAll(ResourceType.GROUP, search, shown);
    }

    @GET
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("provisioning:read")
    @Operation(summary = "Find a group that another system may look after")
    @APIResponse(responseCode = "200", description = "The group",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "404", description = UNKNOWN)
    public Response find(@PathParam("id") UUID id, @Valid @BeanParam ShownDTO shown) {
        return endpoints.find(ResourceType.GROUP, id, shown);
    }

    @POST
    @RunOnVirtualThread
    @RequiresPermission("provisioning:write")
    @Operation(summary = "Create a group from another system", description =
            "It gives no role at first: somebody who may do that decides with `PUT "
            + "/v1/group/{id}/role/{roleId}` what it gives.")
    @RequestBody(content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "201", description = "The new group",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "403", description = TOO_MUCH)
    @APIResponse(responseCode = "409", description = TAKEN)
    public Response create(@Valid @BeanParam ShownDTO shown, @NotNull Map<String, Object> body) {
        return endpoints.create(ResourceType.GROUP, body, shown);
    }

    @PUT
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("provisioning:write")
    @Operation(summary = "Make a group what another system says", description =
            "Who is not in `members` leaves the group.")
    @RequestBody(content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "200", description = "The group as it is now",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "403", description = TOO_MUCH)
    @APIResponse(responseCode = "404", description = UNKNOWN)
    @APIResponse(responseCode = "409", description = TAKEN)
    public Response replace(@PathParam("id") UUID id, @Valid @BeanParam ShownDTO shown,
                            @HeaderParam(HttpHeaders.IF_MATCH) @Size(max = 500) String version,
                            @NotNull Map<String, Object> body) {
        return endpoints.replace(ResourceType.GROUP, id, version, body, shown);
    }

    @PATCH
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("provisioning:write")
    @Operation(summary = "Change a part of a group", description =
            "To put somebody in it, `add` to `members`. To take somebody out, `remove` the path "
            + "`members[value eq \"<id>\"]`.")
    @RequestBody(content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = CHANGES)))
    @APIResponse(responseCode = "200", description =
            "The group as it is now, for who asks with `attributes` or `excludedAttributes`",
            content = @Content(mediaType = Scim.JSON, schema = @Schema(ref = SCHEMA)))
    @APIResponse(responseCode = "204", description = "The group changed")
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
        return endpoints.patch(ResourceType.GROUP, id, version, body, shown);
    }

    @DELETE
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("provisioning:write")
    @Operation(summary = "Delete a group that another system looks after", description =
            "Nobody has a role because of it anymore.")
    @APIResponse(responseCode = "204", description = "The group is not here anymore")
    @APIResponse(responseCode = "403", description = TOO_MUCH)
    @APIResponse(responseCode = "404", description = UNKNOWN)
    public Response delete(@PathParam("id") UUID id,
                           @HeaderParam(HttpHeaders.IF_MATCH) @Size(max = 500) String version) {
        return endpoints.delete(ResourceType.GROUP, id, version);
    }
}
