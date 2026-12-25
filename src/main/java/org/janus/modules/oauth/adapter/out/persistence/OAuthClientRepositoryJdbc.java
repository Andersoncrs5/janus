package org.janus.modules.oauth.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.oauth.application.dto.client.OAuthClientColumn;
import org.janus.modules.oauth.application.dto.client.OAuthClientFilterDTO;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumsIn;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.textsOf;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.valuesOf;

@ApplicationScoped
public class OAuthClientRepositoryJdbc extends GenericJdbcRepository<OAuthClientEntity>

        implements OAuthClientRepository {

    @Override
    public Page<OAuthClientEntity> findAll(OAuthClientFilterDTO filter) {
        Select select = select(filter)
                .filterCode("client_id", filter.getClientId(), filter.getClientIdMatch())
                .filterText("name", filter.getName(), filter.getNameMatch())
                .filterEqual("type", filter.getType())
                .filterEqual("is_trusted", filter.getIsTrusted())
                .filterEqual("is_active", filter.getIsActive());
        if (filter.getGrantType() != null) {
            select.and("? = ANY (grant_types)", filter.getGrantType());
        }
        if (filter.getScope() != null) {
            select.and("? = ANY (scopes)", filter.getScope());
        }
        return page(select, filter, OAuthClientColumn.CREATED_AT);
    }

    @Override
    public Optional<OAuthClientEntity> findByClientId(String clientId) {
        return first(select().where("client_id", clientId));
    }

    @Override
    public List<OAuthClientEntity> findAllByIds(Set<UUID> ids) {
        return ids.isEmpty() ? List.of() : list(select().whereIn("id", ids));
    }

    @Override
    protected String getTableName() {
        return "oauth_clients";
    }

    @Override
    protected void writeColumns(OAuthClientEntity client, Columns columns) {
        columns.setOnInsert("client_id", client.getClientId())
                .setOnInsert("type", client.getType())
                .set("name", client.getName())
                .set("grant_types", valuesOf(client.getGrantTypes()))
                .set("scopes", client.getScopes().toArray(String[]::new))
                .set("audiences", client.getAudiences().toArray(String[]::new))
                .set("redirect_uris", client.getRedirectUris().toArray(String[]::new))
                .set("post_logout_redirect_uris", client.getPostLogoutRedirectUris().toArray(String[]::new))
                .set("backchannel_logout_uri", client.getBackchannelLogoutUri())
                .set("home_page", client.getHomePage())
                .set("privacy_policy", client.getPrivacyPolicy())
                .set("terms", client.getTerms())
                .set("requires_pkce", client.getRequiresPkce())
                .set("is_trusted", client.getIsTrusted())
                .set("is_active", client.getIsActive());
    }

    @Override
    protected OAuthClientEntity mapRow(ResultSet rs) throws SQLException {
        OAuthClientEntity client = new OAuthClientEntity();
        mapBaseFields(client, rs);
        client.setClientId(rs.getString("client_id"));
        client.setName(rs.getString("name"));
        client.setType(EnumValue.of(ClientType.class, rs.getString("type")));
        client.setGrantTypes(enumsIn(rs, "grant_types", GrantType.class));
        client.setScopes(textsOf(rs, "scopes"));
        client.setAudiences(List.copyOf(textsOf(rs, "audiences")));
        client.setRedirectUris(textsOf(rs, "redirect_uris"));
        client.setPostLogoutRedirectUris(textsOf(rs, "post_logout_redirect_uris"));
        client.setBackchannelLogoutUri(rs.getString("backchannel_logout_uri"));
        client.setHomePage(rs.getString("home_page"));
        client.setPrivacyPolicy(rs.getString("privacy_policy"));
        client.setTerms(rs.getString("terms"));
        client.setRequiresPkce(rs.getBoolean("requires_pkce"));
        client.setIsTrusted(rs.getBoolean("is_trusted"));
        client.setIsActive(rs.getBoolean("is_active"));
        return client;
    }
}
