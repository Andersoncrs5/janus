package org.janus.modules.identity.adapter.out.persistence;

import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.PersonalDataRepository;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Asks every repository what it has. The SQL comes from the code, never from a request.
 */
@ApplicationScoped
public class PersonalDataRepositoryJdbc implements PersonalDataRepository {

    private static final String PERSON = "(SELECT CAST(? AS UUID) AS me) person";

    private final List<PersonalData> tables;
    private final JdbcExecutor jdbc;
    private final JsonCodec json;

    /**
     * The account is the last one, because the others may look for its e-mail before it goes.
     */
    PersonalDataRepositoryJdbc(@All List<HasPersonalData> repositories, JdbcExecutor jdbc, JsonCodec json) {
        this.tables = repositories.stream()
                .map(HasPersonalData::personalData)
                .sorted(Comparator
                        .comparing((PersonalData data) -> data.table().equals(UserEntity.TABLE_NAME))
                        .thenComparing(PersonalData::name))
                .toList();
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Map<String, List<Map<String, Object>>> find(UUID userId, int limit) {
        Map<String, List<Map<String, Object>>> found = new LinkedHashMap<>();
        for (PersonalData data : tables.reversed()) {
            if (!data.copied().isEmpty()) {
                found.put(data.name(), jdbc.list(
                        new SqlStatement(copyOf(data, limit), List.of(userId)),
                        rs -> json.fieldsIn(rs.getString(1))));
            }
        }
        return found;
    }

    private static String copyOf(PersonalData data, int limit) {
        return "SELECT to_jsonb(rows) FROM (SELECT DISTINCT %s FROM %s, %s WHERE %s ORDER BY 1 DESC LIMIT %d) rows"
                .formatted(String.join(", ", data.namedColumns()), data.table(), PERSON, data.whose(), limit);
    }

    @Override
    public void erase(UUID userId) {
        for (PersonalData data : tables) {
            if (!data.stays()) {
                jdbc.execute(new SqlStatement(erasureOf(data), List.of(userId)));
            }
        }
    }

    private static String erasureOf(PersonalData data) {
        return data.change() == null
                ? "DELETE FROM %s USING %s WHERE %s".formatted(data.table(), PERSON, data.whose())
                : "UPDATE %s SET %s FROM %s WHERE %s".formatted(data.table(), data.change(), PERSON, data.whose());
    }
}
