package org.janus.modules.reliability.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.application.dto.deadletter.DeadLetterColumn;
import org.janus.modules.reliability.application.dto.deadletter.DeadLetterFilterDTO;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retentions;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.queue.HasQueue;
import org.janus.shared.infrastructure.persistence.queue.Queue;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeadLetterRepositoryJdbc implements DeadLetterRepository, HasOldRows, HasQueue, HasPersonalData {

    private static final String TABLE = "dead_letters";

    private final JdbcExecutor jdbc;
    private final Retentions retentions;

    @Override
    public void insert(DeadLetter letter) {
        jdbc.execute(new Delete(TABLE).where("id", letter.id()).toSql());
        jdbc.execute(new Insert(TABLE)
                .set("id", letter.id())
                .set("queue", letter.queue())
                .set("type", letter.type())
                .set("subject", letter.subject())
                .set("payload", letter.payload())
                .set("reason", letter.reason())
                .set("created_at", letter.createdAt())
                .set("died_at", letter.diedAt())
                .set("traceparent", letter.traceparent())
                .toSql());
    }

    @Override
    public Optional<DeadLetter> findById(UUID id) {
        return jdbc.first(new Select(TABLE).where("id", id).toSql(), DeadLetterRepositoryJdbc::mapRow);
    }

    @Override
    public Optional<DeadLetter> findForUpdate(UUID id) {
        return jdbc.first(new Delete(TABLE).where("id", id).returning("*").toSql(), DeadLetterRepositoryJdbc::mapRow);
    }

    @Override
    public Page<DeadLetter> findAll(DeadLetterFilterDTO filter) {
        Select select = new Select(TABLE)
                .filterEqual("id", filter.getId())
                .filterEqual("queue", filter.getQueue())
                .filterCode("type", filter.getType(), filter.getTypeMatch())
                .filterCode("subject", filter.getSubject(), filter.getSubjectMatch())
                .filterText("reason", filter.getReason(), filter.getReasonMatch())
                .filterBetween("created_at", filter.getCreatedAtMin(), filter.getCreatedAtMax())
                .filterBetween("died_at", filter.getDiedAtMin(), filter.getDiedAtMax());
        return jdbc.page(select, filter, DeadLetterColumn.CREATED_AT, DeadLetterRepositoryJdbc::mapRow);
    }

    @Override
    public List<UUID> findOldest(String queue, int limit) {
        return jdbc.list(new Select(TABLE).columns("id").where("queue", queue)
                .orderBy("created_at", "id").limit(limit).toSql(), rs -> rs.getObject("id", UUID.class));
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("dead_letters")
                .withWhose("subject = CAST(me AS TEXT) AND type <> 'user.deleted'");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "died_at", retentions.of(History.DEAD_LETTERS));
    }

    @Override
    public Queue queue() {
        return new Queue("dead-letters", TABLE, "died_at", "TRUE");
    }

    private static DeadLetter mapRow(ResultSet rs) throws SQLException {
        return new DeadLetter(
                rs.getObject("id", UUID.class),
                rs.getString("queue"),
                rs.getString("type"),
                rs.getString("subject"),
                rs.getString("payload"),
                rs.getString("reason"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("died_at", OffsetDateTime.class),
                rs.getString("traceparent"));
    }
}
