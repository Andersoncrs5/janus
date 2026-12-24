package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.security.Authenticated;
import io.smallrye.common.annotation.RunOnVirtualThread;
import lombok.RequiredArgsConstructor;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.janus.modules.authentication.port.in.session.IRevokeAllUserAccessUseCase;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.authentication.port.in.auth.ILoginUseCase;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.idempotency.Idempotent;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

@Path("/v1/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class AuthController {

    private final ILoginUseCase login;
    private final JsonWebToken jwt;
    private final IRevokeAllUserAccessUseCase revokeAllUserAccess;
    private final IRegisterUseCase register;

    @POST
    @Idempotent
    @Path("/register")
    @RunOnVirtualThread
    public Response register(
            @NotNull @Valid CreateUserDTO dto,
            @HeaderParam("X-Forwarded-For") String ipAddress,
            @HeaderParam("User-Agent") String userAgent) {

        Result<TokenResponse> result =
                register.execute(
                        dto,
                        ipAddress,
                        userAgent
                );

        return Responses.of(result, "User created!");
    }

    @POST
    @Idempotent
    @Path("/login")
    @RunOnVirtualThread
    public Response login(
            @NotNull @Valid LoginUserDTO dto,
            @HeaderParam("X-Forwarded-For") String ipAddress,
            @HeaderParam("User-Agent") String userAgent) {

        Result<TokenResponse> result =
                login.execute(
                        dto,
                        ipAddress,
                        userAgent
                );

        return Responses.of(result, "User logged!");
    }

    @POST
    @Idempotent
    @Path("/logout-all")
    @RunOnVirtualThread
    @Authenticated
    public Response logoutAll() {
        UUID userId = UUID.fromString(jwt.getSubject());

        Result<Void> result = revokeAllUserAccess.execute(userId);

        return Responses.of(result, "All sessions and tokens revoked successfully!");
    }

}