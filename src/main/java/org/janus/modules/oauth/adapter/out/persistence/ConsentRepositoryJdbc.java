package org.janus.modules.oauth.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.out.ConsentRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.textsOf;

@ApplicationScoped
@RequiredArgsConstructor
public class ConsentRepositoryJdbc implements ConsentRepository {

    private static final String ADD = """
            INSERT INTO oauth_consents AS consent (user_id, oauth_client_id, scopes)
            VALUES (?, ?, ?)
            ON CONFLICT (user_id, oauth_client_id) DO UPDATE
            SET scopes = ARRAY(SELECT DISTINCT unnest(consent.scopes || EXCLUDED.scopes)),
                updated_at = CURRENT_TIMESTAMP
            """;

    private final JdbcExecutor jdbc;

    @Override
    public Set<String> scopesOf(UUID userId, UUID clientId) {
        return jdbc.first(
                new Select("oauth_consents").where("user_id", userId).where("oauth_client_id", clientId).toSql(),
                rs -> textsOf(rs, "scopes")).orElse(Set.of());
    }

    @Override
    public void add(UUID userId, UUID clientId, Set<String> scopes) {
        jdbc.execute(new SqlStatement(ADD, List.of(userId, clientId, scopes.toArray(String[]::new))));
    }
}
