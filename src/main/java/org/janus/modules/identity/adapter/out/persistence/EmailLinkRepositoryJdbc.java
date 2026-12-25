package org.janus.modules.identity.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.modules.identity.port.out.EmailLinkRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class EmailLinkRepositoryJdbc implements EmailLinkRepository, HasOldRows, HasPersonalData {

    private static final String TABLE = "email_links";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(EmailLink link, String tokenHash, OffsetDateTime expiresAt) {
        jdbc.execute(new Insert(TABLE)
                .set("user_id", link.userId())
                .set("purpose", link.purpose())
                .set("email", link.email())
                .set("token_hash", tokenHash)
                .set("expires_at", expiresAt)
                .toSql());
    }

    /**
     * Locks the user before the link, in the same order as who changes a user and then forgets the links.
     */
    @Override
    public Optional<EmailLink> findForUpdate(LinkPurpose purpose, String tokenHash, OffsetDateTime now) {
        return jdbc.first(new Select("users u")
                .columns("l.user_id, l.purpose, l.email")
                .join("email_links l ON l.user_id = u.id")
                .where("l.token_hash", tokenHash)
                .where("l.purpose", purpose)
                .and("l.expires_at > ?", now)
                .and("u.is_active AND u.deleted_at IS NULL")
                .forUpdate()
                .toSql(), EmailLinkRepositoryJdbc::mapRow);
    }

    @Override
    public void delete(UUID userId, Set<LinkPurpose> purposes) {
        jdbc.execute(new Delete(TABLE)
                .where("user_id", userId)
                .whereIn("purpose", purposes)
                .toSql());
    }

    @Override
    public void deleteOtherAddresses(UUID userId, String email) {
        jdbc.execute(new Delete(TABLE)
                .where("user_id", userId)
                .and("email <> ?", email)
                .toSql());
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("email_links").copying("created_at", "purpose", "email", "expires_at");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ZERO);
    }

    private static EmailLink mapRow(ResultSet rs) throws SQLException {
        return new EmailLink(
                rs.getObject("user_id", UUID.class),
                EnumValue.of(LinkPurpose.class, rs.getString("purpose")),
                rs.getString("email"));
    }
}
