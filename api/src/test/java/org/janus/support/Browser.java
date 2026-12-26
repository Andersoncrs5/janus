package org.janus.support;

import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.FormElement;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.config;
import static io.restassured.RestAssured.given;
import static io.restassured.config.EncoderConfig.encoderConfig;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Uses the pages as a person does in a browser without JavaScript: opens them, fills in their forms and keeps the
 * cookies.
 */
public class Browser {

    private static final String NAVIGATION = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8";

    /**
     * What Janus calls itself, whatever the port that the test uses.
     */
    private static final String JANUS = "http://localhost:8081";

    private final String address = BaseTest.anyAddress();
    private final Map<String, String> cookies = new HashMap<>();
    private Response answer;
    private Document page;

    public Browser open(String path) {
        return show(request().urlEncodingEnabled(false).when().get(path));
    }

    /**
     * What a browser does with a cookie that ends before the others.
     */
    public Browser forget(String cookie) {
        cookies.remove(cookie);
        return this;
    }

    /**
     * Goes where the answer sends the browser, which is another page of Janus.
     */
    public Browser follow() {
        assertThat(goesTo()).startsWith(JANUS);
        return open(goesTo().substring(JANUS.length()));
    }

    /**
     * Sends the form of the page.
     *
     * @param typed what the person fills in. Any value checks a checkbox, and the one of a button presses it
     */
    public Browser submit(Map<String, String> typed) {
        return submit("main form", typed);
    }

    /**
     * @param selector which form, when the page has more than one
     */
    public Browser submit(String selector, Map<String, String> typed) {
        FormElement form = page.expectForm(selector);
        typed.forEach((name, value) -> {
            Element field = form.expectFirst("[name=" + name + "]");
            if (field.is("[type=checkbox]")) {
                field.attr("checked", true);
            } else if (!field.is("button")) {
                field.val(value);
            }
        });
        RequestSpecification request = request().header("Sec-Fetch-Site", "same-origin");
        form.formData().forEach(field -> request.formParam(field.key(), field.value()));
        form.select("button[name]").stream().map(button -> button.attr("name")).distinct()
                .filter(typed::containsKey)
                .forEach(name -> request.formParam(name, typed.get(name)));
        return show(request.when().post(form.attr("action")));
    }

    public Browser submit() {
        return submit(Map.of());
    }

    private RequestSpecification request() {
        return given()
                .config(config().encoderConfig(encoderConfig().defaultContentCharset(StandardCharsets.UTF_8)))
                .accept(NAVIGATION)
                .header("X-Forwarded-For", address)
                .cookies(cookies)
                .redirects().follow(false);
    }

    private Browser show(Response answer) {
        answer.getDetailedCookies().forEach(cookie -> {
            if (cookie.getMaxAge() == 0) {
                cookies.remove(cookie.getName());
            } else {
                cookies.put(cookie.getName(), cookie.getValue());
            }
        });
        this.answer = answer;
        this.page = Jsoup.parse(answer.asString());
        return this;
    }

    public Response answer() {
        return answer;
    }

    public int status() {
        return answer.statusCode();
    }

    /**
     * @return the address where the answer sends the browser
     */
    public String goesTo() {
        return answer.getHeader("Location");
    }

    public String title() {
        return page.expectFirst("h1").text();
    }

    /**
     * @return everything that the person reads
     */
    public String text() {
        return page.expectFirst("main").text();
    }

    /**
     * @return what is in a field of the page
     */
    public String typed(String name) {
        return page.expectFirst("main form [name=" + name + "]").val();
    }

    /**
     * @return where the page goes on by itself
     */
    public String next() {
        return page.expectFirst("meta[http-equiv=refresh]").attr("content").replaceFirst("^0;url=", "");
    }

    /**
     * @return where the link with this text goes
     */
    public String link(String text) {
        return page.expectFirst("a:containsOwn(" + text + ")").attr("href");
    }
}
