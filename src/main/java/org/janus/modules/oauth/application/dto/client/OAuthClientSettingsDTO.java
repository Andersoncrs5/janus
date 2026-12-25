package org.janus.modules.oauth.application.dto.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.shared.domain.validations.SingleLine;

import java.util.List;
import java.util.Set;

import static java.util.Objects.requireNonNullElse;

/**
 * How an application is, when it is created and when it changes. What is missing gets the safest value.
 *
 * @param clientId               who the application says it is. A random id, when there is none here
 * @param grantTypes             how it gets tokens
 * @param scopes                 what it may ask for: scopes of OpenID Connect and slugs of permissions
 * @param audiences              who accepts its access tokens. The first one is for who does not choose
 * @param redirectUris           where a browser may return to after a login
 * @param postLogoutRedirectUris where a browser may return to after a logout
 * @param backchannelLogoutUri   where Janus tells that a user logged out
 * @param homePage               its site, which the users see a link to
 * @param requiresPkce           whether its logins need PKCE. Only one that has a server may do without it
 * @param isTrusted              whether nobody asks the users if it may know about them
 */
@Builder
public record OAuthClientSettingsDTO(
        @Size(min = 3, max = 100)
        @Pattern(regexp = "[A-Za-z0-9._~-]*", message = "must have only letters, numbers and . _ ~ -")
        String clientId,
        @NotBlank @Size(max = 100) @SingleLine String name,
        @NotNull ClientType type,
        @NotEmpty Set<@NotNull GrantType> grantTypes,
        @Size(max = 200) Set<@NotBlank @Size(max = 150) String> scopes,
        @Size(max = 50) List<@NotBlank @Size(max = 500) @SingleLine String> audiences,
        @Size(max = 50) Set<@NotNull @Size(max = 2000) String> redirectUris,
        @Size(max = 50) Set<@NotNull @Size(max = 2000) String> postLogoutRedirectUris,
        @Size(max = 2000) String backchannelLogoutUri,
        @Size(max = 2000) String homePage,
        @Size(max = 2000) String privacyPolicy,
        @Size(max = 2000) String terms,
        Boolean requiresPkce,
        Boolean isTrusted,
        Boolean isActive
) {
    public OAuthClientSettingsDTO {
        name = name == null ? null : name.strip();
        scopes = requireNonNullElse(scopes, Set.of());
        audiences = requireNonNullElse(audiences, List.of());
        redirectUris = requireNonNullElse(redirectUris, Set.of());
        postLogoutRedirectUris = requireNonNullElse(postLogoutRedirectUris, Set.of());
        requiresPkce = requireNonNullElse(requiresPkce, true);
        isTrusted = requireNonNullElse(isTrusted, false);
        isActive = requireNonNullElse(isActive, true);
    }
}
