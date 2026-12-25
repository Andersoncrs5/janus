package org.janus.shared.domain.client;

import jakarta.annotation.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * What somebody uses, as people call it. It does not repeat what the program says it is, which could be any text, and
 * stays the same after an update.
 *
 * @param name   {@code null} when nobody here knows the program
 * @param system {@code null} when it does not say it, or is not a browser
 */
public record Program(@Nullable String name, @Nullable String system) {

    private static final Program UNKNOWN = new Program(null, null);

    /**
     * What gives each one away, the most peculiar first: most browsers say that they are others too.
     */
    private static final Map<String, String> BROWSERS = new LinkedHashMap<>();
    private static final Map<String, String> SYSTEMS = new LinkedHashMap<>();
    private static final Map<String, String> OTHERS = new LinkedHashMap<>();
    private static final Map<String, String> DISGUISES = Map.of("Android", "Linux", "iPhone", "Mac", "iPad", "Mac");

    static {
        BROWSERS.put("Edg", "Edge");
        BROWSERS.put("OPR/", "Opera");
        BROWSERS.put("SamsungBrowser/", "Samsung Internet");
        BROWSERS.put("Firefox/", "Firefox");
        BROWSERS.put("FxiOS/", "Firefox");
        BROWSERS.put("Chrome/", "Chrome");
        BROWSERS.put("CriOS/", "Chrome");
        BROWSERS.put("Safari/", "Safari");

        SYSTEMS.put("iPhone", "iPhone");
        SYSTEMS.put("iPad", "iPad");
        SYSTEMS.put("Android", "Android");
        SYSTEMS.put("Windows", "Windows");
        SYSTEMS.put("Macintosh", "Mac");
        SYSTEMS.put("CrOS", "ChromeOS");
        SYSTEMS.put("Linux", "Linux");

        OTHERS.put("okhttp/", "an Android app");
        OTHERS.put("CFNetwork/", "an app for Apple devices");
        OTHERS.put("curl/", "curl");
        OTHERS.put("PostmanRuntime/", "Postman");
        OTHERS.put("python", "Python");
        OTHERS.put("Python", "Python");
        OTHERS.put("Go-http-client/", "Go");
        OTHERS.put("Java", "Java");
        OTHERS.put("node", "Node.js");
        OTHERS.put("axios/", "Node.js");
    }

    public static Program of(@Nullable String userAgent) {
        if (userAgent == null) {
            return UNKNOWN;
        }
        String browser = find(BROWSERS, userAgent);
        return browser == null ? new Program(find(OTHERS, userAgent), null)
                : new Program(browser, find(SYSTEMS, userAgent));
    }

    public String description() {
        if (name == null) {
            return "another program";
        }
        return system == null ? name : name + " on " + system;
    }

    /**
     * @return whether both can be the same program on the same device. A phone or a tablet that asks for the pages of a
     *         computer says that it is one
     */
    public boolean couldBe(Program other) {
        return Objects.equals(name, other.name) && Objects.equals(familyOf(system), familyOf(other.system));
    }

    @Nullable
    private static String familyOf(@Nullable String system) {
        return system == null ? null : DISGUISES.getOrDefault(system, system);
    }

    @Nullable
    private static String find(Map<String, String> names, String userAgent) {
        return names.entrySet().stream()
                .filter(entry -> userAgent.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst().orElse(null);
    }
}
