package org.janus.modules.authorization.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.authorization.application.dto.group.CreateGroupDTO;
import org.janus.modules.authorization.application.dto.group.GroupDTO;
import org.janus.modules.authorization.application.dto.group.GroupFilterDTO;
import org.janus.modules.authorization.application.dto.group.GroupMemberDTO;
import org.janus.modules.authorization.application.dto.group.GroupMemberFilterDTO;
import org.janus.modules.authorization.application.dto.group.UpdateGroupDTO;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.modules.authorization.application.mapper.GroupMapper;
import org.janus.modules.authorization.application.mapper.RoleMapper;
import org.janus.modules.authorization.port.in.group.IManageGroupMembersUseCase;
import org.janus.modules.authorization.port.in.group.IManageGroupRolesUseCase;
import org.janus.modules.authorization.port.in.group.IManageGroupsUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.List;
import java.util.UUID;

@Tag(name = "Groups")
@Path("/v1/group")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class GroupController {

    private static final String UNKNOWN = "There is no such group";
    private static final String NOT_ENOUGH = "A role of the group can do more than you";

    private final IManageGroupsUseCase groups;
    private final IManageGroupMembersUseCase members;
    private final IManageGroupRolesUseCase roles;
    private final GroupMapper mapper;
    private final RoleMapper roleMapper;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("groups:read")
    @Operation(summary = "Search the groups")
    @APIResponse(responseCode = "200", description = "A page of groups")
    public RestResponse<Page<GroupDTO>> findAll(@Valid @BeanParam GroupFilterDTO filter) {
        return RestResponse.ok(groups.findAll(filter).map(mapper::toDTO));
    }

    @GET
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("groups:read")
    @Operation(summary = "Find a group")
    @APIResponse(responseCode = "200", description = "The group")
    @APIResponse(responseCode = "404", description = UNKNOWN)
    public RestResponse<Answer<GroupDTO>> find(@PathParam("id") UUID id) {
        return Responses.of(groups.find(id), mapper::toDTO, "OK!");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("groups:create")
    @Operation(summary = "Create a group", description = "It has nobody and gives nothing at first.")
    @APIResponse(responseCode = "201", description = "The new group")
    @APIResponse(responseCode = "409", description = "Another group has this name")
    public RestResponse<Answer<GroupDTO>> create(@NotNull @Valid CreateGroupDTO dto) {
        return Responses.of(groups.create(dto), mapper::toDTO, "Group created!");
    }

    @PATCH
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("groups:update")
    @Operation(summary = "Change a group", description = "What is missing stays as it is. With `isProvisioned` another "
            + "system decides who is in it, through SCIM, and nobody else does.")
    @APIResponse(responseCode = "200", description = "The group as it is now")
    @APIResponse(responseCode = "403", description = NOT_ENOUGH + ", so you cannot let another system give it to people")
    @APIResponse(responseCode = "404", description = UNKNOWN)
    @APIResponse(responseCode = "409", description =
            "Another group has this name\n"
            + "Somebody else changed it at the same time")
    public RestResponse<Answer<GroupDTO>> update(@PathParam("id") UUID id, @NotNull @Valid UpdateGroupDTO dto) {
        return Responses.of(groups.update(id, dto, currentUser.caller()), mapper::toDTO, "Group changed!");
    }

    @DELETE
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("groups:delete")
    @Operation(summary = "Delete a group", description = "Nobody has a role because of it anymore.")
    @APIResponse(responseCode = "200", description = "The group was deleted")
    @APIResponse(responseCode = "403", description = "Only a master takes the administrator role")
    @APIResponse(responseCode = "404", description = UNKNOWN)
    public RestResponse<Answer<Void>> delete(@PathParam("id") UUID id) {
        return Responses.of(groups.delete(id, currentUser.caller()), "Group deleted!");
    }

    @GET
    @Path("{id}/member")
    @RunOnVirtualThread
    @RequiresPermission("groups:read")
    @Operation(summary = "Search who is in a group")
    @APIResponse(responseCode = "200", description = "A page of members")
    @APIResponse(responseCode = "404", description = UNKNOWN)
    public RestResponse<Page<GroupMemberDTO>> findMembers(
            @PathParam("id") UUID id, @Valid @BeanParam GroupMemberFilterDTO filter) {
        return Responses.page(members.findAll(id, filter), mapper::toDTO);
    }

    @PUT
    @Idempotent
    @Path("{id}/member/{userId}")
    @RunOnVirtualThread
    @RequiresPermission("groups:manage-members")
    @Operation(summary = "Add a user to a group", description = "The user has the roles of the group from then on.")
    @APIResponse(responseCode = "200", description = "The user is in the group, also when they were before")
    @APIResponse(responseCode = "403", description = "You cannot add yourself\n" + NOT_ENOUGH)
    @APIResponse(responseCode = "404", description = "There is no such group or user")
    @APIResponse(responseCode = "409", description = "Another system decides who is in it (`provisioned_group`)")
    public RestResponse<Answer<Void>> addMember(@PathParam("id") UUID id, @PathParam("userId") UUID userId) {
        return Responses.of(members.add(id, userId, currentUser.caller()), "The user is in the group!");
    }

    @DELETE
    @Idempotent
    @Path("{id}/member/{userId}")
    @RunOnVirtualThread
    @RequiresPermission("groups:manage-members")
    @Operation(summary = "Take a user out of a group", description =
            "The user does not have the roles of the group anymore, unless they come from somewhere else too.")
    @APIResponse(responseCode = "200", description = "The user is not in the group anymore")
    @APIResponse(responseCode = "403", description = "Only a master takes the administrator role")
    @APIResponse(responseCode = "404", description = "There is no such group, or the user is not in it")
    @APIResponse(responseCode = "409", description = "Another system decides who is in it (`provisioned_group`)")
    public RestResponse<Answer<Void>> removeMember(@PathParam("id") UUID id, @PathParam("userId") UUID userId) {
        return Responses.of(members.remove(id, userId, currentUser.caller()), "The user is not in the group anymore!");
    }

    @GET
    @Path("{id}/role")
    @RunOnVirtualThread
    @RequiresPermission("groups:read")
    @Operation(summary = "See which roles a group gives")
    @APIResponse(responseCode = "200", description = "The roles, by their slug")
    @APIResponse(responseCode = "404", description = UNKNOWN)
    public RestResponse<Answer<List<RoleDTO>>> findRoles(@PathParam("id") UUID id) {
        return Responses.of(roles.findAll(id), roleMapper::toDTO, "OK!");
    }

    @PUT
    @Idempotent
    @Path("{id}/role/{roleId}")
    @RunOnVirtualThread
    @RequiresPermission("groups:manage-roles")
    @Operation(summary = "Give a role to everybody in a group", description =
            "Who gets into the group later has it too. When the group is provisioned, the other system decides who that is.")
    @APIResponse(responseCode = "200", description = "The group gives the role, also when it did before")
    @APIResponse(responseCode = "400", description = "The role is not active")
    @APIResponse(responseCode = "403", description =
            "You are in the group\n"
            + "The role can do more than you\n"
            + "Only a master gives the administrator role, and only the settings give the master role")
    @APIResponse(responseCode = "404", description = "There is no such group or role")
    public RestResponse<Answer<Void>> giveRole(@PathParam("id") UUID id, @PathParam("roleId") UUID roleId) {
        return Responses.of(roles.give(id, roleId, currentUser.caller()), "The group gives the role!");
    }

    @DELETE
    @Idempotent
    @Path("{id}/role/{roleId}")
    @RunOnVirtualThread
    @RequiresPermission("groups:manage-roles")
    @Operation(summary = "Take a role from a group")
    @APIResponse(responseCode = "200", description = "The group does not give the role anymore")
    @APIResponse(responseCode = "403", description = "Only a master takes the administrator role")
    @APIResponse(responseCode = "404", description = "There is no such group or role, or the group does not give it")
    public RestResponse<Answer<Void>> takeRole(@PathParam("id") UUID id, @PathParam("roleId") UUID roleId) {
        return Responses.of(roles.take(id, roleId, currentUser.caller()), "The group does not give the role anymore!");
    }
}
