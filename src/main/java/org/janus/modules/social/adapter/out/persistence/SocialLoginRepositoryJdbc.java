package org.janus.modules.social.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.port.out.SocialLoginRepository;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Delete;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class SocialLoginRepositoryJdbc extends GenericJdbcRepository<SocialLoginEntity>

        implements SocialLoginRepository, HasPersonalData {

    @Override
    public List<SocialLoginEntity> findByUserId(UUID userId) {
        return list(select().where("user_id", userId).orderBy("created_at", "id"));
    }

    @Override
    public Optional<SocialLoginEntity> findByIdentityForUpdate(String provider, String subject) {
        return first(select().where("provider", provider).where("subject", subject).forUpdate());
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jdbc.execute(new Delete(getTableName()).where("user_id", userId).toSql());
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(getTableName())
                .copying("created_at", "provider", "subject AS id_at_provider", "label AS account", "last_used_at",
                        "deleted_at");
    }

    @Override
    protected String getTableName() {
        return "social_logins";
    }

    @Override
    protected void writeColumns(SocialLoginEntity login, Columns columns) {
        columns.setOnInsert("user_id", login.getUserId())
                .setOnInsert("provider", login.getProvider())
                .setOnInsert("subject", login.getSubject())
                .set("label", login.getLabel())
                .set("last_used_at", login.getLastUsedAt());
    }

    @Override
    protected SocialLoginEntity mapRow(ResultSet rs) throws SQLException {
        SocialLoginEntity login = new SocialLoginEntity();
        mapBaseFields(login, rs);
        login.setUserId(rs.getObject("user_id", UUID.class));
        login.setProvider(rs.getString("provider"));
        login.setSubject(rs.getString("subject"));
        login.setLabel(rs.getString("label"));
        login.setLastUsedAt(rs.getObject("last_used_at", OffsetDateTime.class));
        return login;
    }
}
