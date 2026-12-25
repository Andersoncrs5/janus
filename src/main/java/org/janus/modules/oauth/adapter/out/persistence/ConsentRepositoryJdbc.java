package org.janus.modules.oauth.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.login.Consent;
import org.janus.modules.oauth.port.out.ConsentRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.textsOf;

@ApplicationScoped
@RequiredArgsConstructor
public class ConsentRepositoryJdbc implements ConsentRepository, HasPersonalData {

    private static final String TABLE = "oauth_consents";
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
                new Select(TABLE).where("user_id", userId).where("oauth_client_id", clientId).toSql(),
                rs -> textsOf(rs, "scopes")).orElse(Set.of());
    }

    @Override
    public void add(UUID userId, UUID clientId, Set<String> scopes) {
        jdbc.execute(new SqlStatement(ADD, List.of(userId, clientId, scopes.toArray(String[]::new))));
    }

    @Override
    public List<Consent> findByUserId(UUID userId) {
        return jdbc.list(new Select(TABLE).where("user_id", userId).toSql(), rs -> new Consent(
                rs.getObject("oauth_client_id", UUID.class),
                textsOf(rs, "scopes"),
                rs.getObject("created_at", OffsetDateTime.class)));
    }

    @Override
    public boolean delete(UUID userId, UUID clientId) {
        return jdbc.execute(new Delete(TABLE)
                .where("user_id", userId).where("oauth_client_id", clientId).toSql()) > 0;
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("oauth_consents")
                .withName("allowedApplications")
                .copying("created_at", "(SELECT name FROM oauth_clients WHERE id = oauth_client_id) AS application",
                        "scopes", "updated_at");
    }
}
