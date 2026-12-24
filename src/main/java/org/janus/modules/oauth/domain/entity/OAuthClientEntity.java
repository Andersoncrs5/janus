package org.janus.modules.oauth.domain.entity;

import jakarta.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.shared.domain.base.BaseEntity;

import java.util.List;
import java.util.Set;

/**
 * An application that gets tokens from Janus: to log users in, or to act for itself.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthClientEntity extends BaseEntity {

    /**
     * Who the application says it is, in what other systems read too. It never changes and no other application gets it.
     */
    private String clientId;

    /**
     * What the users know it by.
     */
    private String name;

    private ClientType type;

    private Set<GrantType> grantTypes;

    /**
     * What it may ask for: scopes of OpenID Connect and slugs of permissions.
     */
    @Builder.Default
    private Set<String> scopes = Set.of();

    /**
     * Who accepts its access tokens. The first one is for who does not choose.
     */
    @Builder.Default
    private List<String> audiences = List.of();

    /**
     * Where a browser may return to after a login.
     */
    @Builder.Default
    private Set<String> redirectUris = Set.of();

    /**
     * Where a browser may return to after a logout.
     */
    @Builder.Default
    private Set<String> postLogoutRedirectUris = Set.of();

    /**
     * Where Janus tells that a user logged out.
     */
    @Nullable
    private String backchannelLogoutUri;

    @Nullable
    private String homePage;

    @Nullable
    private String privacyPolicy;

    @Nullable
    private String terms;

    @Builder.Default
    private Boolean requiresPkce = true;

    /**
     * Whether it belongs to who runs Janus, so nobody asks the users whether it may know about them.
     */
    @Builder.Default
    private Boolean isTrusted = false;

    @Builder.Default
    private Boolean isActive = true;

    public boolean isPublic() {
        return type == ClientType.PUBLIC;
    }

    public boolean uses(GrantType grantType) {
        return grantTypes.contains(grantType);
    }

    public boolean logsUsersIn() {
        return uses(GrantType.AUTHORIZATION_CODE);
    }

    /**
     * @return whether Janus tells it that a user logged out
     */
    public boolean hearsLogouts() {
        return isActive && backchannelLogoutUri != null;
    }
}
