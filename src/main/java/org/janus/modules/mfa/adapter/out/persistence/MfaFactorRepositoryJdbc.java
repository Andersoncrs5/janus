package org.janus.modules.mfa.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.factor.MfaFactorType;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class MfaFactorRepositoryJdbc extends GenericJdbcRepository<MfaFactorEntity>
        implements MfaFactorRepository, HasPersonalData {

    @Override
    public Optional<MfaFactorEntity> findByUserId(UUID userId) {
        return first(ofUser(userId));
    }

    @Override
    public Optional<MfaFactorEntity> findByUserIdForUpdate(UUID userId) {
        return first(ofUser(userId).forUpdate());
    }

    private Select ofUser(UUID userId) {
        return select().where("user_id", userId).where("type", MfaFactorType.TOTP);
    }

    @Override
    public boolean useStep(UUID id, long step) {
        return execute(update()
                .set("last_used_step", step)
                .where("id", id)
                .and("(last_used_step IS NULL OR last_used_step < ?)", step)) > 0;
    }

    @Override
    public int deleteByUserId(UUID userId) {
        return jdbc.execute(new Delete(getTableName()).where("user_id", userId).toSql());
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(getTableName())
                .withName("secondFactors")
                .copying("created_at", "type", "friendly_name AS name", "enabled_at", "deleted_at");
    }

    @Override
    protected String getTableName() {
        return "mfa_factors";
    }

    @Override
    protected void writeColumns(MfaFactorEntity factor, Columns columns) {
        columns.setOnInsert("user_id", factor.getUserId())
                .setOnInsert("type", factor.getType())
                .set("secret", factor.getSecret())
                .set("friendly_name", factor.getFriendlyName())
                .set("enabled_at", factor.getEnabledAt())
                .set("last_used_step", factor.getLastUsedStep());
    }

    @Override
    protected MfaFactorEntity mapRow(ResultSet rs) throws SQLException {
        MfaFactorEntity factor = new MfaFactorEntity();
        mapBaseFields(factor, rs);
        factor.setUserId(rs.getObject("user_id", UUID.class));
        factor.setType(EnumValue.of(MfaFactorType.class, rs.getString("type")));
        factor.setSecret(rs.getString("secret"));
        factor.setFriendlyName(rs.getString("friendly_name"));
        factor.setEnabledAt(rs.getObject("enabled_at", OffsetDateTime.class));
        factor.setLastUsedStep(rs.getObject("last_used_step", Long.class));
        return factor;
    }
}
