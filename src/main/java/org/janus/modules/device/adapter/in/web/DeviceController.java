package org.janus.modules.device.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.device.application.dto.DeviceDTO;
import org.janus.modules.device.application.dto.DeviceFilterDTO;
import org.janus.modules.device.application.dto.RenameDeviceDTO;
import org.janus.modules.device.application.dto.UserDeviceDTO;
import org.janus.modules.device.application.dto.UserDeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.port.in.IAdministerDevicesUseCase;
import org.janus.modules.device.port.in.IManageDevicesUseCase;
import org.janus.modules.device.port.in.ITrustDeviceUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Devices")
@Path("/v1/device")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class DeviceController {

    private final IManageDevicesUseCase devices;
    private final ITrustDeviceUseCase trust;
    private final IAdministerDevicesUseCase administration;
    private final CurrentUser currentUser;
    private final CurrentClient client;

    @GET
    @RunOnVirtualThread
    @RequiresSession
    @Parameter(ref = "DeviceToken")
    @Operation(summary = "List your devices", description =
            "Also the ones that you threw out: `isRevoked=false` leaves them out.")
    @APIResponse(responseCode = "200", description = "A page of your devices")
    public RestResponse<Page<DeviceDTO>> findMine(@Valid @BeanParam DeviceFilterDTO filter) {
        return Responses.page(Result.ok(devices.find(currentUser.id(), filter)), this::describe);
    }

    @GET
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresSession
    @Parameter(ref = "DeviceToken")
    @Operation(summary = "Find one of your devices")
    @APIResponse(responseCode = "200", description = "The device")
    @APIResponse(responseCode = "404", description = "You have no such device")
    public RestResponse<Answer<DeviceDTO>> findOne(@PathParam("id") UUID id) {
        return Responses.of(devices.find(currentUser.id(), id), this::describe, "Device found!");
    }

    @PATCH
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Parameter(ref = "DeviceToken")
    @Operation(summary = "Give another name to a device")
    @APIResponse(responseCode = "200", description = "The device as it is now")
    @APIResponse(responseCode = "404", description = "You have no such device")
    public RestResponse<Answer<DeviceDTO>> rename(@PathParam("id") UUID id, @NotNull @Valid RenameDeviceDTO dto) {
        return Responses.of(devices.rename(currentUser.id(), id, dto.name()), this::describe, "Device renamed!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Operation(summary = "Forget a device", description =
            "Ends its sessions and deletes it for good. To end them and keep it in the history, revoke it.")
    @APIResponse(responseCode = "200", description = "The device is gone")
    @APIResponse(responseCode = "404", description = "You have no such device")
    public RestResponse<Answer<Void>> forget(@PathParam("id") UUID id) {
        return Responses.of(devices.forget(currentUser.id(), id), "Device forgotten!");
    }

    @POST
    @Path("/{id}/trust")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Parameter(ref = "DeviceToken")
    @Operation(summary = "Trust a device", description =
            "A login with it needs no second factor for a while. What asks for two factors still asks for them.")
    @APIResponse(responseCode = "200", description = "The device, with `trustedUntil`")
    @APIResponse(responseCode = "403", description =
            "Nobody may trust devices here (`device_trust_disabled`)\n"
            + "You have a second factor, and this session did not show it (`mfa_required`)")
    @APIResponse(responseCode = "404", description = "You have no such device")
    @APIResponse(responseCode = "409", description = "You threw the device out (`device_revoked`)")
    public RestResponse<Answer<DeviceDTO>> trust(@PathParam("id") UUID id) {
        return Responses.of(trust.trust(currentUser.id(), id, currentUser.caller().withTwoFactors()),
                this::describe, "Device trusted!");
    }

    @DELETE
    @Path("/{id}/trust")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Parameter(ref = "DeviceToken")
    @Operation(summary = "Stop trusting a device")
    @APIResponse(responseCode = "200", description = "The device. Its logins need the second factor again")
    @APIResponse(responseCode = "404", description = "You have no such device")
    public RestResponse<Answer<DeviceDTO>> endTrust(@PathParam("id") UUID id) {
        return Responses.of(trust.end(currentUser.id(), id), this::describe, "Device not trusted anymore!");
    }

    @POST
    @Path("/{id}/revoke")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Parameter(ref = "DeviceToken")
    @Operation(summary = "Throw out a device", description =
            "Ends its sessions. It stays in the list with `revokedAt`, and is another device if somebody logs in with it.")
    @APIResponse(responseCode = "200", description = "The device, with `revokedAt`")
    @APIResponse(responseCode = "404", description = "You have no such device")
    public RestResponse<Answer<DeviceDTO>> revoke(@PathParam("id") UUID id) {
        return Responses.of(devices.revoke(currentUser.id(), id), this::describe, "Device thrown out!");
    }

    @GET
    @Path("/user")
    @RunOnVirtualThread
    @RequiresPermission("devices:read")
    @Operation(summary = "Search the devices of everybody", description =
            "`userId` for the ones of somebody, `isSuspicious=true` for the ones that may be in other hands.")
    @APIResponse(responseCode = "200", description = "A page of devices")
    public RestResponse<Page<UserDeviceDTO>> findAll(@Valid @BeanParam UserDeviceFilterDTO filter) {
        return Responses.page(Result.ok(administration.find(filter)), UserDeviceDTO::of);
    }

    @POST
    @Path("/user/{userId}/{id}/revoke")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("devices:revoke")
    @Operation(summary = "Throw out a device of a user")
    @APIResponse(responseCode = "200", description = "The device. Its sessions ended")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "The user has no such device")
    public RestResponse<Answer<UserDeviceDTO>> revokeOf(@PathParam("userId") UUID userId, @PathParam("id") UUID id) {
        return Responses.of(administration.revoke(userId, id, currentUser.caller()), UserDeviceDTO::of,
                "Device of the user thrown out!");
    }

    private DeviceDTO describe(DeviceEntity device) {
        return DeviceDTO.of(device, client.info().device());
    }
}
