package org.janus.modules.oauth.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.login.AuthorizationCode;
import org.janus.modules.oauth.domain.login.CodeChallenge;
import org.janus.modules.oauth.domain.login.UsedCode;
import org.janus.modules.oauth.port.out.AuthorizationCodeRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Update;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.textsOf;

@ApplicationScoped
@RequiredArgsConstructor
public class AuthorizationCodeRepositoryJdbc implements AuthorizationCodeRepository, HasOldRows, HasPersonalData {

    private static final String TABLE = "oauth_codes";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(String codeHash, AuthorizationCode code) {
        CodeChallenge challenge = code.challenge();
        jdbc.execute(new Insert(TABLE)
                .set("id", code.id())
                .set("code_hash", codeHash)
                .set("oauth_client_id", code.clientId())
                .set("session_id", code.sessionId())
                .set("redirect_uri", code.redirectUri())
                .set("scopes", code.scopes().toArray(String[]::new))
                .set("resource", code.resource())
                .set("nonce", code.nonce())
                .set("code_challenge", challenge == null ? null : challenge.value())
                .set("expires_at", code.expiresAt())
                .toSql());
    }

    @Override
    public Optional<UsedCode> use(String codeHash) {
        return jdbc.first(
                new Update(TABLE).setExpression("uses = uses + 1").where("code_hash", codeHash).returning("*").toSql(),
                AuthorizationCodeRepositoryJdbc::mapRow);
    }

    /**
     * Nobody gets anything for an old code, but until this deletes it, who shows it again ends what it gave.
     */
    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("oauth_codes")
                .withWhose("session_id IN (SELECT id FROM sessions WHERE user_id = me)");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ofDays(1));
    }

    private static UsedCode mapRow(ResultSet rs) throws SQLException {
        AuthorizationCode code = AuthorizationCode.builder()
                .id(rs.getObject("id", UUID.class))
                .clientId(rs.getObject("oauth_client_id", UUID.class))
                .sessionId(rs.getObject("session_id", UUID.class))
                .redirectUri(rs.getString("redirect_uri"))
                .scopes(textsOf(rs, "scopes"))
                .resource(rs.getString("resource"))
                .nonce(rs.getString("nonce"))
                .challenge(Optional.ofNullable(rs.getString("code_challenge")).map(CodeChallenge::new).orElse(null))
                .expiresAt(rs.getObject("expires_at", OffsetDateTime.class))
                .build();
        return new UsedCode(code, rs.getInt("uses"));
    }
}
