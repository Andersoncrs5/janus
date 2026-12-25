package org.janus.modules.notification.adapter.out.mail;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("EmailLayout")
class EmailLayoutTest {

    private static final EmailMessage EMAIL = new EmailMessage("ana@example.org", "Tom & Jerry", List.of("First.", "1 < 2"),
            new EmailMessage.Action("Open", "https://id.janus.org/open?a=1&b=2"), List.of("Last."));

    @Inject
    EmailLayout layout;

    @Test
    @DisplayName("writes the text for who does not see HTML")
    void text() {
        assertThat(layout.text(EMAIL)).isEqualTo("""
                First.

                1 < 2

                Open:
                https://id.janus.org/open?a=1&b=2

                Last.

                --\s
                Janus
                """);
    }

    @Test
    @DisplayName("leaves no empty place where there is nothing to do or to add")
    void shortText() {
        assertThat(layout.text(new EmailMessage("ana@example.org", "Hello", List.of("Hi."), null, List.of())))
                .isEqualTo("""
                        Hi.

                        --\s
                        Janus
                        """);
    }

    @Test
    @DisplayName("writes the HTML, in which no text is taken for markup")
    void html() {
        assertThat(layout.html(EMAIL))
                .contains("<title>Tom &amp; Jerry</title>", "1 &lt; 2", "Last.", "Janus")
                .contains("href=\"https://id.janus.org/open?a=1&amp;b=2\"")
                .doesNotContain("1 < 2", "{");
    }
}
