package org.janus.modules.social.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.social.application.dto.login.SocialLoginDTO;
import org.janus.modules.social.port.in.login.IAdministerSocialLoginsUseCase;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.List;
import java.util.UUID;

@Tag(name = "Social logins")
@Path("/v1/social-login")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class SocialLoginController {

    private final IManageSocialLoginsUseCase socialLogins;
    private final IAdministerSocialLoginsUseCase administration;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresSession
    @Operation(summary = "List the accounts that log in as you")
    @APIResponse(responseCode = "200", description = "The accounts")
    public RestResponse<Answer<List<SocialLoginDTO>>> find() {
        return Responses.of(Result.ok(SocialLoginDTO.of(socialLogins.find(currentUser.id()))), "Social logins found!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Remove an account that logs in as you")
    @APIResponse(responseCode = "200", description = "It does not log in as you anymore")
    @APIResponse(responseCode = "404", description = "You have no such account")
    public RestResponse<Answer<Void>> remove(@PathParam("id") UUID id) {
        return Responses.of(socialLogins.remove(currentUser.id(), id), "Social login removed!");
    }

    @GET
    @Path("/user/{userId}")
    @RunOnVirtualThread
    @RequiresPermission("social-logins:read")
    @Operation(summary = "List the accounts that log in as a user")
    @APIResponse(responseCode = "200", description = "The accounts")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<List<SocialLoginDTO>>> findOf(@PathParam("userId") UUID userId) {
        return Responses.of(administration.find(userId).map(SocialLoginDTO::of), "Social logins found!");
    }

    @DELETE
    @Path("/user/{userId}/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "social-logins:revoke", recent = true)
    @Operation(summary = "Remove an account that logs in as a user")
    @APIResponse(responseCode = "200", description = "It does not log in as the user anymore")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "The user has no such account")
    public RestResponse<Answer<Void>> revoke(@PathParam("userId") UUID userId, @PathParam("id") UUID id) {
        return Responses.of(
                administration.remove(userId, id, currentUser.caller()), "Social login of the user removed!");
    }
}
