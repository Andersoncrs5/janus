package org.janus.modules.oauth.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.login.OAuthRefreshToken;
import org.janus.modules.oauth.port.out.OAuthRefreshTokenRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.Update;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class OAuthRefreshTokenRepositoryJdbc implements OAuthRefreshTokenRepository, HasOldRows {

    private static final String TABLE = "oauth_refresh_tokens";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(String tokenHash, UUID grantId, OffsetDateTime expiresAt) {
        jdbc.execute(new Insert(TABLE)
                .set("token_hash", tokenHash)
                .set("oauth_grant_id", grantId)
                .set("expires_at", expiresAt)
                .toSql());
    }

    @Override
    public Optional<OAuthRefreshToken> find(String tokenHash) {
        return first(new Select(TABLE).where("token_hash", tokenHash));
    }

    @Override
    public Optional<OAuthRefreshToken> findForUpdate(String tokenHash) {
        return first(new Select(TABLE).where("token_hash", tokenHash).forUpdate());
    }

    private Optional<OAuthRefreshToken> first(Select select) {
        return jdbc.first(select.toSql(), rs -> new OAuthRefreshToken(
                rs.getObject("oauth_grant_id", UUID.class),
                rs.getObject("used_at", OffsetDateTime.class),
                rs.getObject("expires_at", OffsetDateTime.class)));
    }

    @Override
    public void use(String tokenHash, OffsetDateTime now) {
        jdbc.execute(new Update(TABLE)
                .set("used_at", now)
                .where("token_hash", tokenHash)
                .and("used_at IS NULL")
                .toSql());
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ofDays(1));
    }
}
