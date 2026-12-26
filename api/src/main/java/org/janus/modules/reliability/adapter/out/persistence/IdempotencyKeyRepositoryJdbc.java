package org.janus.modules.reliability.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.DELETE;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.idempotency.IdempotencyRecord;
import org.janus.modules.reliability.domain.idempotency.IdempotentRequest;
import org.janus.modules.reliability.port.out.IdempotencyKeyRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class IdempotencyKeyRepositoryJdbc implements IdempotencyKeyRepository, HasOldRows, HasPersonalData {

    private static final String RESERVE = """
            INSERT INTO idempotency_keys (caller, idempotency_key, fingerprint, expires_at)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (caller, idempotency_key) DO UPDATE
            SET id = EXCLUDED.id, fingerprint = EXCLUDED.fingerprint, response = NULL,
                expires_at = EXCLUDED.expires_at, created_at = EXCLUDED.created_at
            WHERE idempotency_keys.expires_at <= CURRENT_TIMESTAMP
            RETURNING id
            """;
    private static final String FIND = """
            SELECT fingerprint, response FROM idempotency_keys
            WHERE caller = ? AND idempotency_key = ? AND expires_at > CURRENT_TIMESTAMP
            """;
    private static final String COMPLETE = "UPDATE idempotency_keys SET response = ?, expires_at = ? WHERE id = ?";
    private static final String DELETE = "DELETE FROM idempotency_keys WHERE id = ?";

    private final JdbcExecutor jdbc;

    @Override
    public Optional<UUID> reserve(IdempotentRequest request, OffsetDateTime expiresAt) {
        return jdbc.first(new SqlStatement(RESERVE,
                        List.of(request.caller(), request.key(), request.fingerprint(), expiresAt)),
                rs -> rs.getObject("id", UUID.class));
    }

    @Override
    public Optional<IdempotencyRecord> find(IdempotentRequest request) {
        return jdbc.first(new SqlStatement(FIND, List.of(request.caller(), request.key())),
                rs -> new IdempotencyRecord(rs.getString("fingerprint"), rs.getString("response")));
    }

    @Override
    public void complete(UUID reservation, String response, OffsetDateTime expiresAt) {
        jdbc.execute(new SqlStatement(COMPLETE, List.of(response, expiresAt, reservation)));
    }

    @Override
    public void delete(UUID reservation) {
        jdbc.execute(new SqlStatement(DELETE, List.of(reservation)));
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.kept("idempotency_keys", "The answers of the last day, encrypted")
                .withWhose("caller = CAST(me AS TEXT)");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows("idempotency_keys", "expires_at", Duration.ZERO);
    }
}
