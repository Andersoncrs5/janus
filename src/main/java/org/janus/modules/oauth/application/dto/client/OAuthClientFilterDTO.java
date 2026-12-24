package org.janus.modules.oauth.application.dto.client;

import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.shared.domain.base.FilterBaseDTO;

import java.util.List;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthClientFilterDTO extends FilterBaseDTO {

    @QueryParam("clientId")
    private String clientId;

    @QueryParam("name")
    private String name;

    @QueryParam("type")
    private ClientType type;

    @QueryParam("grantType")
    private GrantType grantType;

    @QueryParam("scope")
    private String scope;

    @QueryParam("isActive")
    private Boolean isActive;

    @QueryParam("orders")
    @Builder.Default
    private List<OAuthClientOrder> orders = List.of(OAuthClientOrder.NAME);
}
