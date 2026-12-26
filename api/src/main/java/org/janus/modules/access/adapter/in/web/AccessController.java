package org.janus.modules.access.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.ParameterIn;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.access.application.dto.AccessHolderDTO;
import org.janus.modules.access.application.dto.AccessQuestionDTO;
import org.janus.modules.access.application.dto.UserAccessDTO;
import org.janus.modules.access.domain.AccessAnswer;
import org.janus.modules.access.domain.AccessQuestion;
import org.janus.modules.access.port.in.IFindUserAccessUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.StepUpRequiredException;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Problem;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestPath;
import org.jboss.resteasy.reactive.RestQuery;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

/**
 * Answers the applications that leave to Janus the question of who may do what.
 */
@Tag(name = "Access")
@Path("/v1/access")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class AccessController {

    private final TokenHolder tokenHolder;
    private final IFindUserAccessUseCase findUserAccess;

    /**
     * @param audience the API that asks, when it is not the one of Janus
     */
    @GET
    @Path("/me")
    @PermitAll
    @RunOnVirtualThread
    @SecurityRequirement(name = "token")
    @SecurityRequirement(name = "apiKey")
    @Operation(summary = "Say who has the token or the key that came")
    @APIResponse(responseCode = "200", description = "Who they are and what they may do")
    @APIResponse(responseCode = "401", description = "The token is for another API than `audience`")
    public RestResponse<Answer<AccessHolderDTO>> me(@Size(max = 500) @RestQuery String audience) {
        return Responses.of(Result.ok(tokenHolder.find(audience)), AccessHolderDTO::of, "OK!");
    }

    /**
     * Answers a gateway only with the status: 204 lets the request in, 401 and 403 do not. The gateway may repeat the
     * headers of the request here, whatever they are.
     */
    @GET
    @Path("/verify")
    @PermitAll
    @RunOnVirtualThread
    @Produces(MediaType.WILDCARD)
    @SecurityRequirement(name = "token")
    @SecurityRequirement(name = "apiKey")
    @Operation(summary = "Tell a gateway whether to let a request in",
            description = "Give what it needs in `role`, `permission` and `match`, as in the address "
                    + "`?permission=users:read&permission=users:update&match=any`. The gateway only has to look at the "
                    + "status.")
    @APIResponse(responseCode = "204", description = "Let it in. The headers `X-Janus-*` say who it is")
    @APIResponse(responseCode = "400", description = "There is no question, or a part of it that nobody understands")
    @APIResponse(responseCode = "401", description =
            "The token is for another API than `audience`\n"
            + "A role waits for a login with a second factor (`mfa_required`)")
    @APIResponse(responseCode = "403", description = "The caller does not have what the question asks for")
    @Parameter(name = "permission", in = ParameterIn.QUERY, description =
            "Slug of a permission. It may come many times",
            schema = @Schema(type = SchemaType.ARRAY, implementation = String.class))
    @Parameter(name = "role", in = ParameterIn.QUERY, description = "Slug of a role. It may come many times",
            schema = @Schema(type = SchemaType.ARRAY, implementation = String.class))
    @Parameter(name = "match", in = ParameterIn.QUERY, schema = @Schema(enumeration = {"all", "any"}))
    @Parameter(name = "audience", in = ParameterIn.QUERY, schema = @Schema(type = SchemaType.STRING))
    public Response verify(@Context UriInfo address) {
        MultivaluedMap<String, String> query = address.getQueryParameters();
        Result<AccessQuestion> question = QuestionInAddress.read(query);
        if (question.isFailure()) {
            return Responses.problem(Problem.of(question));
        }
        Caller holder = tokenHolder.find(query.getFirst("audience"));
        AccessAnswer answer = question.getData().ask(holder.roles(), holder.permissions());
        if (answer.allowed()) {
            return HolderHeaders.with(holder);
        }
        if (holder.secondFactorMissing()) {
            throw StepUpRequiredException.secondFactor();
        }
        return Responses.problem(403, "This needs " + answer.missing());
    }

    /**
     * @param audience the API that asks, when it is not the one of Janus
     */
    @POST
    @Path("/check")
    @PermitAll
    @RunOnVirtualThread
    @Consumes(MediaType.APPLICATION_JSON)
    @SecurityRequirement(name = "token")
    @SecurityRequirement(name = "apiKey")
    @Operation(summary = "Ask whether the caller has roles and permissions")
    @APIResponse(responseCode = "200", description = "The answer to each part of the question")
    @APIResponse(responseCode = "401", description = "The token is for another API than `audience`")
    public RestResponse<Answer<AccessAnswer>> check(
            @Size(max = 500) @RestQuery String audience, @NotNull @Valid AccessQuestionDTO question) {
        Caller holder = tokenHolder.find(audience);
        return Responses.of(Result.ok(question.toQuestion().ask(holder.roles(), holder.permissions())), "OK!");
    }

    @GET
    @Path("/user/{userId}")
    @RunOnVirtualThread
    @RequiresPermission("access:read")
    @Operation(summary = "Find what a user may do now")
    @APIResponse(responseCode = "200", description =
            "The roles and permissions of the user, and where each one comes from")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<UserAccessDTO>> ofUser(@RestPath UUID userId) {
        return Responses.of(findUserAccess.execute(userId), "OK!");
    }

    @POST
    @Path("/user/{userId}/check")
    @RunOnVirtualThread
    @RequiresPermission("access:read")
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Ask whether a user has roles and permissions")
    @APIResponse(responseCode = "200", description = "The answer to each part of the question")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<AccessAnswer>> checkUser(
            @RestPath UUID userId, @NotNull @Valid AccessQuestionDTO question) {
        return Responses.of(findUserAccess.execute(userId),
                access -> question.toQuestion().ask(access.roles(), access.permissions()), "OK!");
    }
}
