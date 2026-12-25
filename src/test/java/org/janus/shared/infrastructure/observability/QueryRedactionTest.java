package org.janus.shared.infrastructure.observability;

import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.ReadWriteSpan;
import io.opentelemetry.semconv.UrlAttributes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@Tag("unit")
@DisplayName("Query redaction")
class QueryRedactionTest {

    private final QueryRedaction redaction = new QueryRedaction();

    @ParameterizedTest(name = "{0} becomes {1}")
    @CsvSource({
            "token=secret, token=REDACTED",
            "id_token_hint=a.b.c&state=x=y&max_age=, id_token_hint=REDACTED&state=REDACTED&max_age=REDACTED",
            "flag&code=1, flag&code=REDACTED"
    })
    @DisplayName("leaves only the names of the parameters")
    void namesOnly(String query, String expected) {
        ReadWriteSpan span = mock(ReadWriteSpan.class);
        when(span.getAttribute(UrlAttributes.URL_QUERY)).thenReturn(query);

        redaction.onStart(Context.root(), span);

        verify(span).setAttribute(UrlAttributes.URL_QUERY, expected);
    }

    @Test
    @DisplayName("does nothing to what has no query")
    void withoutQuery() {
        ReadWriteSpan span = mock(ReadWriteSpan.class);

        redaction.onStart(Context.root(), span);

        verify(span).getAttribute(UrlAttributes.URL_QUERY);
        verifyNoMoreInteractions(span);
    }
}
