package org.janus.modules.reliability.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.domain.entity.InboxEntity;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.enums.InboxStatusEnum;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import static java.util.Objects.requireNonNullElse;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumOf;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumsOf;

@ApplicationScoped
public class InboxRepositoryJdbc extends GenericJdbcRepository<InboxEntity> implements InboxRepository {

    private static final String STATUS = "inbox_status_enum";

    @Override
    public Page<InboxEntity> findAll(InboxFilterDTO filter) {
        return page(
                select(filter)
                        .filterContains("message_key", filter.getMessageKey())
                        .filterContains("consumer_group", filter.getConsumerGroup())
                        .filterIn("status", enumsOf(STATUS, filter.getStatus()))
                        .filterContains("response_payload", filter.getResponsePayload())
                        .filterFrom("response_code", filter.getResponseCodeMin())
                        .filterTo("response_code", filter.getResponseCodeMax()),
                filter,
                filter.getOrders());
    }

    @Override
    public Optional<InboxEntity> findByMessageKeyAndConsumerGroup(String messageKey, String consumerGroup) {
        return first(select().where("message_key", messageKey).where("consumer_group", consumerGroup));
    }

    @Override
    public boolean existsByMessageKeyAndConsumerGroup(String messageKey, String consumerGroup) {
        return exists(select().where("message_key", messageKey).where("consumer_group", consumerGroup));
    }

    @Override
    public boolean existsByMessageKey(String messageKey) {
        return exists(select().where("message_key", messageKey));
    }

    @Override
    protected String getTableName() {
        return InboxEntity.TABLE_NAME;
    }

    @Override
    protected void writeColumns(InboxEntity inbox, Columns columns) {
        columns.set("message_key", inbox.getMessageKey())
                .set("consumer_group", inbox.getConsumerGroup())
                .set("status", enumOf(STATUS, requireNonNullElse(inbox.getStatus(), InboxStatusEnum.PROCESSING)))
                .set("response_payload", inbox.getResponsePayload())
                .set("response_code", inbox.getResponseCode());
    }

    @Override
    protected InboxEntity mapRow(ResultSet rs) throws SQLException {
        InboxEntity inbox = new InboxEntity();
        mapBaseFields(inbox, rs);
        inbox.setMessageKey(rs.getString("message_key"));
        inbox.setConsumerGroup(rs.getString("consumer_group"));
        inbox.setStatus(InboxStatusEnum.valueOf(rs.getString("status")));
        inbox.setResponsePayload(rs.getString("response_payload"));
        inbox.setResponseCode(rs.getObject("response_code", Integer.class));
        return inbox;
    }
}
