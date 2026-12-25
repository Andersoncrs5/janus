package org.janus.shared.infrastructure.web.page;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.infrastructure.properties.BrandProperties;
import org.janus.shared.infrastructure.properties.PublicAddress;
import org.janus.shared.infrastructure.web.Problem;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Shows pages to people. All of them have the same look, run nothing that is not ours, and only send what people type
 * to this site.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class Pages {

    private static final String REFERRER_POLICY = "Referrer-Policy";
    private static final MediaType HTML = MediaType.TEXT_HTML_TYPE.withCharset(StandardCharsets.UTF_8.name());
    private static final Inline STYLE = Inline.of("/pages/style.css");
    private static final Inline PASSKEYS = Inline.of("/pages/passkey.js");
    private static final Inline SUBMIT = Inline.of("/pages/submit.js");
    private static final String BASE_POLICY = "default-src 'none'; style-src " + STYLE.source()
            + "; img-src data:; base-uri 'none'; frame-ancestors 'none'";
    private static final String POLICY = BASE_POLICY + "; form-action 'self'";

    private final BrandProperties brand;
    private final PublicAddress address;

    @CheckedTemplate(basePath = "page", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Layout(
            String brand,
            String title,
            String style,
            String content,
            @Nullable String script,
            @Nullable String next
    ) implements TemplateInstance {
    }

    @CheckedTemplate(basePath = "page", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Notice(String text, @Nullable Link link) implements TemplateInstance {
    }

    @CheckedTemplate(basePath = "page", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Form(String url, Map<String, String> fields) implements TemplateInstance {
    }

    @CheckedTemplate(basePath = "page", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Failure(String text, List<FieldError> errors, @Nullable String reference) implements TemplateInstance {
    }

    /**
     * @param content what goes in the page under the title
     */
    public Response show(int status, String title, TemplateInstance content) {
        return show(status, layoutOf(title, content, null, null), POLICY);
    }

    /**
     * Shows a page with a button for the passkeys. Its {@code data-options} and {@code data-login} say where Janus
     * gives the question for the browser and takes the answer.
     */
    public Response showWithPasskeys(int status, String title, TemplateInstance content) {
        return show(status, layoutOf(title, content, PASSKEYS, null),
                POLICY + "; script-src " + PASSKEYS.source() + "; connect-src 'self'");
    }

    /**
     * Goes on with another page by itself. It answers the forms whose next page may send the user to another site: a
     * browser does not let a form end up there, not even after a redirect.
     *
     * @param url of a page of this site, or of another one
     */
    public Response goOn(String title, String url) {
        return show(200, layoutOf(title, new Notice("One moment.", new Link("Go on", url)), null, url), POLICY);
    }

    /**
     * Takes the browser to another site, or to an app on the device of the user. A page does it after a form, for the
     * reason that {@link #goOn} gives, and for an app, because a browser may not open one without a click of the user.
     */
    public Response leave(String title, String url, boolean afterForm) {
        return afterForm || !url.startsWith("http") ? goOn(title, url) : seeOther(url);
    }

    /**
     * Sends a form to another site by itself. The policy does not say where a form may go: a browser would also hold
     * it against the pages to which the other site takes the user after it.
     *
     * @param url of the other site
     */
    public Response send(String title, String url, Map<String, String> fields) {
        Response page = show(200, layoutOf(title, new Form(url, fields), SUBMIT, null),
                BASE_POLICY + "; script-src " + SUBMIT.source());
        return Response.fromResponse(page)
                .header(REFERRER_POLICY, null)
                .header(REFERRER_POLICY, "strict-origin")
                .build();
    }

    /**
     * @param path of a page of this site
     */
    public Response redirect(String path) {
        return seeOther(address.of(path));
    }

    private static Response seeOther(String url) {
        return Response.seeOther(URI.create(url)).header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    private Layout layoutOf(
            String title, TemplateInstance content, @Nullable Inline script, @Nullable String next) {
        return new Layout(brand.name(), title, STYLE.text(), content.render(),
                script == null ? null : script.text(), next);
    }

    private static Response show(int status, Layout page, String policy) {
        return Response.status(status)
                .type(HTML)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("Content-Security-Policy", policy)
                // The forms say where they come from only if this site gets the referrer
                .header(REFERRER_POLICY, "same-origin")
                .entity(page.render())
                .build();
    }

    public Response notice(int status, String title, String text, @Nullable Link link) {
        return show(status, title, new Notice(text, link));
    }

    Response failure(Problem problem) {
        return switch (problem.status()) {
            case 404 -> show(404, "Page not found", failure("There is nothing at this address", problem));
            case 500, 503 ->
                    show(problem.status(), "Something went wrong", failure("Try again in a few minutes", problem));
            default -> show(problem.status(), "That did not work", failure(problem.detail(), problem));
        };
    }

    private static Failure failure(String text, Problem problem) {
        return new Failure(text, problem.errors(), problem.traceId());
    }
}
