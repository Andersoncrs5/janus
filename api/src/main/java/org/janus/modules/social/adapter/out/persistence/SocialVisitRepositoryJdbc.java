package org.janus.modules.social.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.visit.Errand;
import org.janus.modules.social.domain.visit.SocialVisit;
import org.janus.modules.social.port.out.SocialVisitRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class SocialVisitRepositoryJdbc implements SocialVisitRepository, HasOldRows, HasPersonalData {

    private static final String TABLE = "social_visits";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(String stateHash, SocialVisit visit, OffsetDateTime expiresAt) {
        jdbc.execute(new Insert(TABLE)
                .set("state_hash", stateHash)
                .set("browser_hash", visit.browserHash())
                .set("provider", visit.provider())
                .set("nonce", visit.nonce())
                .set("code_verifier", visit.codeVerifier())
                .set("destination", visit.errand().destination())
                .set("stays_logged_in", visit.errand().staysLoggedIn())
                .set("link_to", visit.errand().linkTo())
                .set("expires_at", expiresAt)
                .toSql());
    }

    @Override
    public Optional<SocialVisit> take(String stateHash, OffsetDateTime now) {
        return jdbc.first(
                new Delete(TABLE).where("state_hash", stateHash).and("expires_at > ?", now).returning("*").toSql(),
                rs -> new SocialVisit(
                        rs.getString("provider"),
                        rs.getString("browser_hash"),
                        rs.getString("nonce"),
                        rs.getString("code_verifier"),
                        new Errand(
                                rs.getString("destination"),
                                rs.getBoolean("stays_logged_in"),
                                rs.getObject("link_to", UUID.class))));
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("social_visits").withWhose("link_to = me");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ZERO);
    }
}
