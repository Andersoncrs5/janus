package org.janus.modules.mfa.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.mfa.application.dto.factor.ConfirmEnrollmentDTO;
import org.janus.modules.mfa.application.dto.factor.EnrollDTO;
import org.janus.modules.mfa.application.dto.factor.EnrollmentDTO;
import org.janus.modules.mfa.application.dto.factor.RecoveryCodesDTO;
import org.janus.modules.mfa.application.dto.factor.SecondFactorDTO;
import org.janus.modules.mfa.port.in.factor.IAdministerSecondFactorsUseCase;
import org.janus.modules.mfa.port.in.factor.IManageSecondFactorUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Second factor")
@Path("/v1/mfa")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class MfaController {

    private final IManageSecondFactorUseCase secondFactor;
    private final IAdministerSecondFactorsUseCase administration;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresSession
    @Operation(summary = "See your second factor")
    @APIResponse(responseCode = "200", description = "Whether there is one, and how many recovery codes are left")
    public RestResponse<Answer<SecondFactorDTO>> find() {
        return Responses.of(Result.ok(secondFactor.find(currentUser.id())), "Second factor found!");
    }

    @POST
    @Path("/authenticator")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Start to add an authenticator app")
    @APIResponse(responseCode = "200", description = "What to show to the app")
    @APIResponse(responseCode = "409", description = "There is already an app (`mfa_already_enabled`)")
    public RestResponse<Answer<EnrollmentDTO>> enroll(@NotNull @Valid EnrollDTO dto) {
        return Responses.of(secondFactor.enroll(currentUser.id(), dto), "Add it to the app and confirm with a code!");
    }

    @POST
    @Path("/authenticator/confirm")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Operation(summary = "Finish to add an authenticator app")
    @APIResponse(responseCode = "200", description = "The recovery codes. Nobody can show them again")
    @APIResponse(responseCode = "403", description = "The code is wrong (`invalid_code`)")
    @APIResponse(responseCode = "404", description = "Nobody started to add an app")
    @APIResponse(responseCode = "409", description = "There is already an app (`mfa_already_enabled`)")
    public RestResponse<Answer<RecoveryCodesDTO>> confirm(@NotNull @Valid ConfirmEnrollmentDTO dto) {
        return Responses.of(secondFactor.confirm(currentUser.id(), dto.code()), "Authenticator app enabled!");
    }

    @POST
    @Path("/recovery-codes")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Get new recovery codes", description = "The old ones stop working.")
    @APIResponse(responseCode = "200", description = "The new codes. Nobody can show them again")
    @APIResponse(responseCode = "409", description = "There is no app (`mfa_not_enabled`)")
    public RestResponse<Answer<RecoveryCodesDTO>> renewRecoveryCodes() {
        return Responses.of(secondFactor.renewRecoveryCodes(currentUser.id()), "Keep the codes in a safe place!");
    }

    @DELETE
    @Path("/authenticator")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Remove your authenticator app")
    @APIResponse(responseCode = "200", description = "A login only asks for the password now")
    @APIResponse(responseCode = "404", description = "There is no app")
    public RestResponse<Answer<Void>> disable() {
        return Responses.of(secondFactor.disable(currentUser.id()), "Authenticator app removed!");
    }

    @DELETE
    @Path("/user/{userId}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "mfa:reset", recent = true)
    @Operation(summary = "Remove the authenticator app of a user",
            description = "For who lost the phone and the recovery codes.")
    @APIResponse(responseCode = "200", description = "A login of the user only asks for the password now")
    @APIResponse(responseCode = "403", description =
            "You remove your own app as any user does\n"
            + "The user can do more than you")
    @APIResponse(responseCode = "404", description = "The user has no app")
    public RestResponse<Answer<Void>> reset(@PathParam("userId") UUID userId) {
        return Responses.of(administration.reset(userId, currentUser.caller()), "Second factor removed!");
    }
}
