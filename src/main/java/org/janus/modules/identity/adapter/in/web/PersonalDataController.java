package org.janus.modules.identity.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.identity.application.dto.personal.PersonalDataDTO;
import org.janus.modules.identity.port.in.personal.IManagePersonalDataUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

/**
 * What people may ask for about their own data: to have it, and to be forgotten.
 */
@Tag(name = "Personal data")
@Path("/v1/user")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class PersonalDataController {

    private static final String WHAT_A_COPY_HAS = "A copy never has passwords, codes or keys. The same data that many "
            + "rows would repeat comes once.";
    private static final String WHAT_IS_LEFT = "There is no way back. What the law, or the security of the others, lets "
            + "Janus keep for a time only has the id of the user.";

    private final IManagePersonalDataUseCase personalData;
    private final CurrentUser currentUser;

    @GET
    @Path("/me/data")
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Get a copy of your data", description = WHAT_A_COPY_HAS)
    @APIResponse(responseCode = "200", description = "Everything that Janus knows about you")
    public RestResponse<Answer<PersonalDataDTO>> copyMine() {
        return file(personalData.copy(currentUser.id(), currentUser.caller()));
    }

    @DELETE
    @Path("/me/data")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Delete your account and be forgotten now", description = WHAT_IS_LEFT)
    @APIResponse(responseCode = "200", description = "Janus does not know who you were anymore")
    public RestResponse<Answer<Void>> eraseMine() {
        return erased(personalData.erase(currentUser.id(), currentUser.caller()));
    }

    @GET
    @Path("/{userId}/data")
    @RunOnVirtualThread
    @RequiresPermission(value = "users:export", recent = true)
    @Operation(summary = "Get a copy of the data of a user",
            description = WHAT_A_COPY_HAS + " It works for a user who was deleted, too, until Janus forgets them.")
    @APIResponse(responseCode = "200", description = "Everything that Janus knows about the user")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<PersonalDataDTO>> copy(@PathParam("userId") UUID userId) {
        return file(personalData.copy(userId, currentUser.caller()));
    }

    @DELETE
    @Path("/{userId}/data")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "users:erase", recent = true)
    @Operation(summary = "Delete a user and forget them now",
            description = WHAT_IS_LEFT + " It works for a user who was deleted before, too.")
    @APIResponse(responseCode = "200", description = "Janus does not know who the user was anymore")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<Void>> erase(@PathParam("userId") UUID userId) {
        return erased(personalData.erase(userId, currentUser.caller()));
    }

    /**
     * A browser saves it instead of showing it, and nothing on the way keeps it.
     */
    private static RestResponse<Answer<PersonalDataDTO>> file(Result<PersonalDataDTO> result) {
        RestResponse<Answer<PersonalDataDTO>> response = Responses.of(result, "Here is your copy!");
        if (result.isSuccess()) {
            response.getHeaders().putSingle(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=\"janus-data-" + result.getData().userId() + ".json\"");
        }
        return response;
    }

    private static RestResponse<Answer<Void>> erased(Result<Void> result) {
        return Responses.of(result, "User forgotten!");
    }
}
