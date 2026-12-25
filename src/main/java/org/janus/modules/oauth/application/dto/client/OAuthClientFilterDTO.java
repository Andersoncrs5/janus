package org.janus.modules.oauth.application.dto.client;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.shared.domain.filter.FilterBaseDTO;
import org.janus.shared.domain.filter.SortableBy;
import org.janus.shared.domain.filter.TextMatch;
import org.jspecify.annotations.Nullable;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(OAuthClientColumn.class)
public class OAuthClientFilterDTO extends FilterBaseDTO {

    @Size(max = 100)
    @QueryParam("clientId")
    private @Nullable String clientId;

    @QueryParam("clientId_match")
    @Builder.Default
    private TextMatch clientIdMatch = TextMatch.EXACT;

    @Size(max = 100)
    @QueryParam("name")
    private @Nullable String name;

    @QueryParam("name_match")
    @Builder.Default
    private TextMatch nameMatch = TextMatch.CONTAINS;

    @QueryParam("type")
    private @Nullable ClientType type;

    @QueryParam("grantType")
    private @Nullable GrantType grantType;

    @Size(max = 150)
    @QueryParam("scope")
    private @Nullable String scope;

    @QueryParam("isTrusted")
    private @Nullable Boolean isTrusted;

    @QueryParam("isActive")
    private @Nullable Boolean isActive;
}
