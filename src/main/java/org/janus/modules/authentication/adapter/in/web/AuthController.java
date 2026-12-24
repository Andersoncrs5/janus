package org.janus.modules.authentication.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.CompleteLoginDTO;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.RefreshSessionDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.application.dto.session.AccessTokenDTO;
import org.janus.modules.authentication.application.dto.session.StepUpDTO;
import org.janus.modules.authentication.port.in.auth.IChangePasswordUseCase;
import org.janus.modules.authentication.port.in.auth.ICompleteLoginUseCase;
import org.janus.modules.authentication.port.in.auth.ILoginUseCase;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.authentication.port.in.session.IRefreshSessionUseCase;
import org.janus.modules.authentication.port.in.session.IStepUpUseCase;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;

@Path("/v1/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class AuthController {

    private final ILoginUseCase login;
    private final ICompleteLoginUseCase completeLogin;
    private final CurrentUser currentUser;
    private final CurrentClient client;
    private final IManageSessionsUseCase sessions;
    private final IRegisterUseCase register;
    private final IRefreshSessionUseCase refreshSession;
    private final IChangePasswordUseCase changePassword;
    private final IStepUpUseCase stepUp;

    @POST
    @Idempotent
    @Path("/register")
    @RunOnVirtualThread
    @PermitAll
    public Response register(@NotNull @Valid CreateUserDTO dto) {

        Result<TokenResponse> result = register.execute(dto, client.info());

        return Responses.of(result, "User created!");
    }

    @POST
    @Path("/login")
    @RunOnVirtualThread
    @PermitAll
    public Response login(@NotNull @Valid LoginUserDTO dto) {

        Result<LoginOutcome> result = login.execute(dto, client.info());
        boolean waits = result.getData() instanceof LoginOutcome.SecondFactorRequired;
        return Responses.of(result, LoginResponse::of, waits ? "Second factor required!" : "User logged!");
    }

    @POST
    @Path("/login/mfa")
    @RunOnVirtualThread
    @PermitAll
    public Response completeLogin(@NotNull @Valid CompleteLoginDTO dto) {
        Result<TokenResponse> result = completeLogin.execute(dto, client.info());
        return Responses.of(result, "User logged!");
    }

    @POST
    @Idempotent
    @Path("/refresh")
    @RunOnVirtualThread
    @PermitAll
    public Response refresh(@NotNull @Valid RefreshSessionDTO dto) {
        Result<TokenResponse> result = refreshSession.execute(dto.refreshToken(), client.info());

        return Responses.of(result, "Session renewed!");
    }

    @PUT
    @Idempotent
    @Path("/password")
    @RunOnVirtualThread
    @RequiresSession
    public Response changePassword(@NotNull @Valid ChangePasswordDTO dto) {
        Result<TokenResponse> result = changePassword.execute(currentUser.id(), dto, client.info());

        return Responses.of(result, "Password changed!");
    }

    @POST
    @Path("/step-up")
    @RunOnVirtualThread
    @RequiresSession
    public Response stepUp(@NotNull @Valid StepUpDTO dto) {
        Result<AccessTokenDTO> result =
                stepUp.execute(currentUser.id(), currentUser.caller().credentialId(), dto, client.info());
        return Responses.of(result, "Identity confirmed!");
    }

    @POST
    @Idempotent
    @Path("/logout")
    @RunOnVirtualThread
    @RequiresSession
    public Response logout() {
        Result<Void> result = sessions.end(currentUser.id(), currentUser.caller().credentialId());

        return Responses.of(result, "User logged out!");
    }

    @POST
    @Idempotent
    @Path("/logout-all")
    @RunOnVirtualThread
    @RequiresSession
    public Response logoutAll() {
        int ended = sessions.endAll(currentUser.id());

        return Responses.of(Result.ok(ended), "All sessions ended!");
    }

}
