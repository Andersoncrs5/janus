package org.janus.support.contract;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A check that never finds anything looks like a good one.
 */
@Tag("unit")
@Tag("contract")
@DisplayName("The contract of the messages")
class EventDocumentTest {

    private static final String GOOD = """
            {"specversion": "1.0", "id": "6f1c1c9e-0a53-4d0c-9a52-0e4a7a7b7f10", "source": "https://id.example.com",
             "type": "org.janus.command-result.completed", "subject": "5f0f9b0e", "time": "2026-01-31T10:15:30Z",
             "datacontenttype": "application/json",
             "data": {"actor": {"type": "SYSTEM", "id": null}, "commandId": "5f0f9b0e",
             "source": "shop", "command": "user.create", "resultId": "7f1c1c9e-0a53-4d0c-9a52-0e4a7a7b7f10"}}""";

    private final EventDocument document = EventDocument.read();

    @Test
    @DisplayName("agrees with a good message")
    void good() {
        assertThat(document.differencesOf(GOOD)).isEmpty();
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(quoteCharacter = '`', value = {
            "`\"1.0\"`, `\"2.0\"`",
            "`\"specversion\": \"1.0\",`, ``",
            "6f1c1c9e-0a53-4d0c-9a52-0e4a7a7b7f10, 17",
            "2026-01-31T10:15:30Z, yesterday",
            "completed, invented",
            "`\"commandId\": \"5f0f9b0e\"`, `\"commandId\": 17`",
            "`\"commandId\"`, `\"message\"`",
    })
    @DisplayName("notices what is wrong in one: ")
    void wrong(String text, String wrong) {
        assertThat(GOOD).contains(text);
        assertThat(document.differencesOf(GOOD.replace(text, wrong))).isNotEmpty();
    }
}
