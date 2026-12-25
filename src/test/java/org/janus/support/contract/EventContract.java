package org.janus.support.contract;

import io.quarkus.arc.Arc;
import io.quarkus.test.junit.callback.QuarkusTestAfterEachCallback;
import io.quarkus.test.junit.callback.QuarkusTestMethodContext;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compares every event that a test causes with what the contract promises to other systems. Each test proves the contract
 * too, without knowing it.
 */
public class EventContract implements QuarkusTestAfterEachCallback {

    private static final String PREFIX = "org.janus.";
    private static String database = "";
    private static long last;

    @Override
    public void afterEach(QuarkusTestMethodContext context) {
        EventDocument document = EventDocument.read();
        List<String> differences = new ArrayList<>();
        try (Connection connection = Arc.container().instance(DataSource.class).get().getConnection()) {
            startAgainInAnotherDatabase(connection);
            // A message for a user is encrypted, which is a text. KafkaEventPublisherTest compares it when it goes out
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT position, type, data FROM outbox
                    WHERE position > ? AND jsonb_typeof(data::jsonb) = 'object' ORDER BY position""")) {
                statement.setLong(1, last);
                ResultSet events = statement.executeQuery();
                while (events.next()) {
                    last = events.getLong("position");
                    String type = PREFIX + events.getString("type");
                    // Some tests make types up. AsyncApiTest knows that no real one is missing
                    if (document.describes(type)) {
                        differences.addAll(document.differencesOfData(type, events.getString("data")));
                    }
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        assertThat(differences).as("differences between the events and asyncapi.yaml").isEmpty();
    }

    private static void startAgainInAnotherDatabase(Connection connection) throws SQLException {
        String current = connection.getMetaData().getURL();
        if (!current.equals(database)) {
            database = current;
            last = 0;
        }
    }
}
