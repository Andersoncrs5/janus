package org.janus.shared.infrastructure.web.page;

import io.quarkus.qute.TemplateInstance;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.janus.shared.infrastructure.web.Problem;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.FormElement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("Pages")
class PagesTest {

    @Inject
    Pages pages;

    private static List<String> policyOf(Response page) {
        return List.of(page.getHeaderString("Content-Security-Policy").split("; "));
    }

    /**
     * @return how the policy lets in what is between these tags, and nothing else
     */
    private static String sourceOf(String tag, Response page) throws NoSuchAlgorithmException {
        String text = Jsoup.parse((String) page.getEntity()).expectFirst(tag).data();
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        return "'sha256-" + Base64.getEncoder().encodeToString(hash) + "'";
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

    @ParameterizedTest
    @CsvSource({
            "404, Page not found, There is nothing at this address",
            "409, That did not work, What a program would hear",
            "500, Something went wrong, Try again in a few minutes",
            "503, Something went wrong, Try again in a few minutes",
    })
    @DisplayName("say to a person what they can do about a problem")
    void problems(int status, String title, String text) {
        Response page = pages.failure(Problem.of(status, "What a program would hear"));

        assertThat(page.getStatus()).isEqualTo(status);
        assertThat((String) page.getEntity()).contains("<h1>" + title + "</h1>").contains(text);
    }

    @Test
    @DisplayName("may only use the style that goes inside them, and send what people type to this site")
    void policy() throws NoSuchAlgorithmException {
        Response page = pages.notice(200, "Hello", "World", null);

        assertThat(policyOf(page)).containsExactlyInAnyOrder(
                "default-src 'none'",
                "style-src " + sourceOf("style", page),
                "img-src data:",
                "form-action 'self'",
                "base-uri 'none'",
                "frame-ancestors 'none'");
        assertThat(page.getHeaderString("Cache-Control")).isEqualTo("no-store");
        assertThat(page.getHeaderString("Referrer-Policy")).isEqualTo("same-origin");
    }

    @Test
    @DisplayName("run the script of the passkeys only where there is a button for them")
    void passkeys() throws NoSuchAlgorithmException {
        TemplateInstance content = new Pages.Notice("World", null);

        Response page = pages.showWithPasskeys(200, "Hello", content);

        assertThat(policyOf(page)).contains("script-src " + sourceOf("script", page), "connect-src 'self'");
        assertThat(policyOf(pages.show(200, "Hello", content)))
                .noneMatch(directive -> directive.startsWith("script-src") || directive.startsWith("connect-src"));
    }

    @Test
    @DisplayName("send a form to another site by themselves, which hears where it comes from")
    void form() throws NoSuchAlgorithmException {
        String url = "https://app.example.com/callback?a=b&c=d";

        Response page = pages.send("Going back", url, Map.of("state", "\"><b>"));

        FormElement form = Jsoup.parse((String) page.getEntity()).expectForm("form");
        assertThat(form.attr("method")).isEqualTo("post");
        assertThat(form.attr("action")).isEqualTo(url);
        assertThat(form.formData()).singleElement()
                .returns("state", Connection.KeyVal::key)
                .returns("\"><b>", Connection.KeyVal::value);
        assertThat(policyOf(page))
                .contains("default-src 'none'", "script-src " + sourceOf("script", page))
                .noneMatch(directive -> directive.startsWith("form-action"));
        assertThat(page.getHeaderString("Referrer-Policy")).isEqualTo("strict-origin");
    }

    @ParameterizedTest
    @CsvSource({
            "https://app.example.com/bye, false, 303",
            "https://app.example.com/bye, true, 200",
            "com.example.app:/bye, false, 200"})
    @DisplayName("take the browser to another site, but not right after a form, nor to an app without a click")
    void leave(String url, boolean afterForm, int status) {
        Response page = pages.leave("Going back", url, afterForm);

        assertThat(page.getStatus()).isEqualTo(status);
        assertThat(page.getHeaderString("Cache-Control")).isEqualTo("no-store");
        if (status == 303) {
            assertThat(page.getLocation()).hasToString(url);
        } else {
            Document content = Jsoup.parse((String) page.getEntity());
            assertThat(content.expectFirst("a").attr("href")).isEqualTo(url);
            assertThat(content.expectFirst("meta[http-equiv=refresh]").attr("content")).isEqualTo("0;url=" + url);
        }
    }
}
