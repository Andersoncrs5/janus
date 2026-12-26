package org.janus.modules.oauth.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.Update;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumsIn;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.textsOf;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.valuesOf;

@ApplicationScoped
@RequiredArgsConstructor
public class UserGrantRepositoryJdbc implements UserGrantRepository, HasOldRows, HasPersonalData {

    private static final String TABLE = "oauth_grants";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(UserGrant grant) {
        jdbc.execute(new Insert(TABLE)
                .set("id", grant.id())
                .set("oauth_client_id", grant.clientId())
                .set("user_id", grant.userId())
                .set("session_id", grant.sessionId())
                .set("scopes", grant.scopes().toArray(String[]::new))
                .set("resource", grant.resource())
                .set("authenticated_at", grant.authentication().at())
                .set("authentication_methods", valuesOf(grant.authentication().methods()))
                .set("last_used_at", grant.lastUsedAt())
                .set("expires_at", grant.expiresAt())
                .toSql());
    }

    @Override
    public Optional<UserGrant> findActive(UUID id, OffsetDateTime now) {
        return jdbc.first(active(now).where("id", id).toSql(), UserGrantRepositoryJdbc::mapRow);
    }

    @Override
    public List<UserGrant> findActiveByUserId(UUID userId, OffsetDateTime now) {
        return jdbc.list(active(now).where("user_id", userId).toSql(), UserGrantRepositoryJdbc::mapRow);
    }

    @Override
    public List<UserGrant> findActiveBySessionId(UUID sessionId, OffsetDateTime now) {
        return jdbc.list(active(now).where("session_id", sessionId).toSql(), UserGrantRepositoryJdbc::mapRow);
    }

    private static Select active(OffsetDateTime now) {
        return new Select(TABLE).where("is_revoked", false).and("expires_at > ?", now);
    }

    @Override
    public void use(UUID id, OffsetDateTime now) {
        jdbc.execute(new Update(TABLE).set("last_used_at", now).where("id", id).toSql());
    }

    @Override
    public Optional<UserGrant> revoke(UUID id) {
        return jdbc.first(revoke().where("id", id).returning("*").toSql(), UserGrantRepositoryJdbc::mapRow);
    }

    @Override
    public void revokeBoundTo(UUID sessionId) {
        jdbc.execute(revoke()
                .where("session_id", sessionId)
                .and("NOT (? = ANY (scopes))", OidcScope.OFFLINE_ACCESS.getValue())
                .toSql());
    }

    @Override
    public List<UserGrant> revokeAllByUserId(UUID userId) {
        return revokedBy(revoke().where("user_id", userId));
    }

    @Override
    public List<UserGrant> revokeAllByUserIdAndClientId(UUID userId, UUID clientId) {
        return revokedBy(revoke().where("user_id", userId).where("oauth_client_id", clientId));
    }

    private List<UserGrant> revokedBy(Update revocation) {
        return jdbc.list(revocation.returning("*").toSql(), UserGrantRepositoryJdbc::mapRow);
    }

    private static Update revoke() {
        return new Update(TABLE).set("is_revoked", true).where("is_revoked", false);
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("oauth_grants")
                .withName("applicationLogins")
                .copying("created_at", "(SELECT name FROM oauth_clients WHERE id = oauth_client_id) AS application",
                        "scopes", "last_used_at", "expires_at", "is_revoked AS is_over");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ofDays(1));
    }

    private static UserGrant mapRow(ResultSet rs) throws SQLException {
        return UserGrant.builder()
                .id(rs.getObject("id", UUID.class))
                .clientId(rs.getObject("oauth_client_id", UUID.class))
                .userId(rs.getObject("user_id", UUID.class))
                .sessionId(rs.getObject("session_id", UUID.class))
                .scopes(textsOf(rs, "scopes"))
                .resource(rs.getString("resource"))
                .authentication(new Authentication(
                        rs.getObject("authenticated_at", OffsetDateTime.class),
                        enumsIn(rs, "authentication_methods", AuthenticationMethod.class)))
                .lastUsedAt(rs.getObject("last_used_at", OffsetDateTime.class))
                .expiresAt(rs.getObject("expires_at", OffsetDateTime.class))
                .build();
    }
}
