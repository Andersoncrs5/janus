package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.login.CodeChallenge;
import org.janus.modules.oauth.domain.login.Prompt;
import org.janus.modules.oauth.domain.login.ResponseMode;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.modules.oauth.domain.scope.UserClaims;
import org.janus.modules.oauth.port.in.token.IGiveTokensUseCase;
import org.janus.shared.domain.security.AssuranceLevel;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Tells applications where everything is and what Janus can do, so they only need to know its address (OpenID Connect
 * Discovery 1.0, and RFC 8414 for OAuth 2.0).
 */
@Tag(name = "OAuth 2.0 and OpenID Connect")
@Path("/.well-known")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class DiscoveryController {

    private static final String CACHE_CONTROL = "public, max-age=600";
    private static final List<String> CLIENT_SECRET = List.of("client_secret_basic", "client_secret_post");
    private static final List<String> CLIENT_AUTHENTICATION =
            List.of("client_secret_basic", "client_secret_post", "none");

    private final IGiveTokensUseCase giveTokens;
    private final IRegisterUseCase register;
    private final PublicAddress address;

    @GET
    @Path("/openid-configuration")
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Find the endpoints and what they know how to do (OpenID Connect)")
    @APIResponse(responseCode = "200", description = "The metadata",
            content = @Content(schema = @Schema(ref = "ServerMetadata")))
    public Response openIdConfiguration() {
        return Response.ok(metadata()).header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL).build();
    }

    @GET
    @Path("/oauth-authorization-server")
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Find the endpoints and what they know how to do (OAuth 2.0)")
    @APIResponse(responseCode = "200", description = "The metadata",
            content = @Content(schema = @Schema(ref = "ServerMetadata")))
    public Response authorizationServer() {
        return openIdConfiguration();
    }

    private Map<String, Object> metadata() {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("issuer", address.origin());
        metadata.put("authorization_endpoint", address.of("/oauth2/authorize"));
        metadata.put("token_endpoint", address.of("/oauth2/token"));
        metadata.put("userinfo_endpoint", address.of("/oauth2/userinfo"));
        metadata.put("jwks_uri", address.of("/.well-known/jwks.json"));
        metadata.put("scopes_supported", namesOf(OidcScope.values(), OidcScope::getValue));
        metadata.put("claims_supported", UserClaims.NAMES);
        metadata.put("response_types_supported", List.of("code"));
        metadata.put("response_modes_supported", namesOf(ResponseMode.values(), ResponseMode::getValue));
        metadata.put("grant_types_supported", giveTokens.grantTypes().stream().map(GrantType::getValue).toList());
        metadata.put("token_endpoint_auth_methods_supported", CLIENT_AUTHENTICATION);
        metadata.put("revocation_endpoint", address.of("/oauth2/revoke"));
        metadata.put("revocation_endpoint_auth_methods_supported", CLIENT_AUTHENTICATION);
        metadata.put("introspection_endpoint", address.of("/oauth2/introspect"));
        metadata.put("introspection_endpoint_auth_methods_supported", CLIENT_SECRET);
        metadata.put("end_session_endpoint", address.of("/oauth2/logout"));
        metadata.put("backchannel_logout_supported", true);
        metadata.put("backchannel_logout_session_supported", true);
        metadata.put("code_challenge_methods_supported", List.of(CodeChallenge.METHOD));
        metadata.put("prompt_values_supported", prompts());
        metadata.put("acr_values_supported", namesOf(AssuranceLevel.values(), AssuranceLevel::getReference));
        metadata.put("subject_types_supported", List.of("public"));
        metadata.put("id_token_signing_alg_values_supported", List.of("RS256"));
        metadata.put("authorization_response_iss_parameter_supported", true);
        metadata.put("claims_parameter_supported", false);
        metadata.put("request_parameter_supported", false);
        metadata.put("request_uri_parameter_supported", false);
        return metadata;
    }

    private List<String> prompts() {
        return Arrays.stream(Prompt.values())
                .filter(prompt -> prompt != Prompt.CREATE || register.isOpen())
                .map(Prompt::getValue)
                .toList();
    }

    private static <T> List<String> namesOf(T[] values, Function<T, String> name) {
        return Arrays.stream(values).map(name).toList();
    }
}
