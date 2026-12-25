package org.janus.modules.access.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
    public RestResponse<Answer<AccessHolderDTO>> me(@RestQuery String audience) {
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
    public RestResponse<Answer<AccessAnswer>> check(
            @RestQuery String audience, @NotNull @Valid AccessQuestionDTO question) {
        Caller holder = tokenHolder.find(audience);
        return Responses.of(Result.ok(question.toQuestion().ask(holder.roles(), holder.permissions())), "OK!");
    }

    @GET
    @Path("/user/{userId}")
    @RunOnVirtualThread
    @RequiresPermission("access:read")
    public RestResponse<Answer<UserAccessDTO>> ofUser(@RestPath UUID userId) {
        return Responses.of(findUserAccess.execute(userId), "OK!");
    }

    @POST
    @Path("/user/{userId}/check")
    @RunOnVirtualThread
    @RequiresPermission("access:read")
    @Consumes(MediaType.APPLICATION_JSON)
    public RestResponse<Answer<AccessAnswer>> checkUser(
            @RestPath UUID userId, @NotNull @Valid AccessQuestionDTO question) {
        return Responses.of(findUserAccess.execute(userId),
                access -> question.toQuestion().ask(access.roles(), access.permissions()), "OK!");
    }
}
