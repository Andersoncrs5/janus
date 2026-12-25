package org.janus.modules.activity.adapter.out.persistence;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.modules.activity.domain.request.RequestRecordFilter;
import org.janus.modules.activity.port.out.RequestLogRepository;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.shared.infrastructure.properties.HousekeepingProperties;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;

@ApplicationScoped
@RequiredArgsConstructor
public class RequestLogRepositoryJdbc implements RequestLogRepository, HasOldRows, HasPersonalData {

    private static final String TABLE = "request_records";
    private static final String INSERT = """
            INSERT INTO request_records (occurred_at, method, route, path, status, duration_ms, actor_type, actor_id,
                credential_id, acting_as, ip_address, user_agent, trace_id)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""";

    private final JdbcExecutor jdbc;
    private final HousekeepingProperties housekeeping;

    @Override
    public void insertAll(List<RequestRecord> requests) {
        jdbc.executeAll(requests.stream().map(RequestLogRepositoryJdbc::insert).toList());
    }

    private static SqlStatement insert(RequestRecord request) {
        ClientInfo client = requireNonNullElse(request.client(), new ClientInfo(null, null));
        return new SqlStatement(INSERT, Arrays.asList(
                request.occurredAt(),
                request.method(),
                request.route(),
                request.path(),
                request.status(),
                request.millis(),
                request.actor().type(),
                request.actor().id(),
                request.actor().credentialId(),
                request.actor().actingAs(),
                client.ipAddress(),
                client.userAgent(),
                request.traceId()));
    }

    @Override
    public List<RequestRecord> find(RequestRecordFilter filter, @Nullable Long before, int limit) {
        Select select = withPath(new Select(TABLE), filter.path())
                .filterEqual("actor_id", filter.actorId())
                .filterEqual("credential_id", filter.credentialId())
                .filterEqual("acting_as", filter.actingAs())
                .filterEqual("method", filter.method())
                .filterFrom("status", filter.minStatus())
                .filterTo("status", filter.maxStatus())
                .filterEqual("ip_address", filter.ipAddress())
                .filterEqual("trace_id", filter.traceId())
                .filterFrom("occurred_at", filter.from())
                .filterTo("occurred_at", filter.to());
        if (before != null) {
            select.and("id < ?", before);
        }
        return jdbc.list(select.orderBy("id DESC").limit(limit).toSql(), RequestLogRepositoryJdbc::mapRow);
    }

    private static Select withPath(Select select, @Nullable String path) {
        return path != null && path.endsWith("*")
                ? select.filterStartsWith("path", path.substring(0, path.length() - 1))
                : select.filterEqual("path", path);
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.kept("request_records", "Who asked for what: KEEP_REQUEST_LOG_FOR")
                .withName("requests")
                .withWhose("actor_id = me")
                .copying("CAST(occurred_at AS DATE) AS day", "ip_address", "user_agent");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "occurred_at", housekeeping.keepRequestLogFor());
    }

    private static RequestRecord mapRow(ResultSet rs) throws SQLException {
        String ipAddress = rs.getString("ip_address");
        String userAgent = rs.getString("user_agent");
        return RequestRecord.builder()
                .id(rs.getLong("id"))
                .occurredAt(rs.getObject("occurred_at", OffsetDateTime.class))
                .method(rs.getString("method"))
                .route(rs.getString("route"))
                .path(rs.getString("path"))
                .status(rs.getInt("status"))
                .millis(rs.getInt("duration_ms"))
                .actor(new Actor(
                        EnumValue.of(Actor.Type.class, rs.getString("actor_type")),
                        rs.getObject("actor_id", UUID.class),
                        rs.getObject("credential_id", UUID.class),
                        rs.getObject("acting_as", UUID.class)))
                .client(ipAddress == null && userAgent == null ? null : new ClientInfo(ipAddress, userAgent))
                .traceId(rs.getString("trace_id"))
                .build();
    }
}
