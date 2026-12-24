package org.janus.shared.infrastructure.web.page;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@DisplayName("Pages")
class PagesTest {

    @Inject
    Pages pages;

    private static String policyOf(Response page) {
        return page.getHeaderString("Content-Security-Policy");
    }

    @Test
    @DisplayName("have the look of this site, and never run what somebody typed")
    void content() {
        Response page = pages.notice(404, "Tom & <b>Jerry</b>", "<script>alert(1)</script>",
                new Link("Try \"again\"", "/a?b=c&d=\"e"));

        assertThat(page.getStatus()).isEqualTo(404);
        assertThat(page.getMediaType()).hasToString("text/html;charset=UTF-8");
        assertThat((String) page.getEntity())
                .startsWith("<!DOCTYPE html>")
                .contains("<title>Tom &amp; &lt;b&gt;Jerry&lt;/b&gt; - Janus</title>")
                .contains("<h1>Tom &amp; &lt;b&gt;Jerry&lt;/b&gt;</h1>")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt;")
                .contains("<a href=\"/a?b=c&amp;d=&quot;e\">Try &quot;again&quot;</a>")
                .doesNotContain("<script");
    }

    @Test
    @DisplayName("may only use the style that goes inside them, and send what people type to this site")
    void policy() throws Exception {
        Response page = pages.notice(200, "Hello", "World", null);

        String html = (String) page.getEntity();
        String style = html.substring(html.indexOf("<style>") + "<style>".length(), html.indexOf("</style>"));
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(style.getBytes(StandardCharsets.UTF_8));
        assertThat(policyOf(page).split("; ")).containsExactlyInAnyOrder(
                "default-src 'none'",
                "style-src 'sha256-" + Base64.getEncoder().encodeToString(hash) + "'",
                "img-src data:",
                "form-action 'self'",
                "base-uri 'none'",
                "frame-ancestors 'none'");
        assertThat(page.getHeaderString("Cache-Control")).isEqualTo("no-store");
        assertThat(page.getHeaderString("Referrer-Policy")).isEqualTo("same-origin");
    }
}
