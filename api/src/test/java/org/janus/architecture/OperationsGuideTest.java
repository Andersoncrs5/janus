package org.janus.architecture;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the alerts do is in {@code alerts.test.yml}, for {@code promtool}.
 */
@Tag("unit")
@Tag("architecture")
@DisplayName("Who operates Janus")
class OperationsGuideTest {

    private static final Path OPS = Path.of("../ops");
    private static final Path DEPLOY = OPS.resolve("observability");
    private static final Pattern ALERT = Pattern.compile("- alert: (\\w+)");
    private static final Pattern CHAPTER = Pattern.compile("(?m)^## (Janus\\w+)$");
    private static final Pattern METRIC = Pattern.compile("\\bjanus_\\w+");
    private static final Pattern EVENTS = Pattern.compile("janus_events_total\\{[^}]*type=~?\\\\?\"([^\"\\\\]+)");

    private static final Pattern JOB = Pattern.compile("- job_name: (\\w+)");
    private static final Pattern LABEL = Pattern.compile("\\bjob=~?\"([^\"]+)");

    private static String alerts;
    private static String runbooks;

    @BeforeAll
    static void readFiles() throws IOException {
        alerts = Files.readString(DEPLOY.resolve("prometheus/alerts.yml"));
        runbooks = Files.readString(OPS.resolve("docs/RUNBOOKS.md"));
    }

    private static List<String> all(Pattern pattern, String text) {
        return pattern.matcher(text).results()
                .map(found -> found.groupCount() == 0 ? found.group() : found.group(1)).distinct().toList();
    }

    @Test
    @DisplayName("finds out what to do about each alert, and about nothing that is no alert")
    void chapters() {
        assertThat(all(CHAPTER, runbooks)).hasSizeGreaterThan(15)
                .containsExactlyInAnyOrderElementsOf(all(ALERT, alerts));
    }

    static Stream<String> alerts() throws IOException {
        return all(ALERT, Files.readString(DEPLOY.resolve("prometheus/alerts.yml"))).stream();
    }

    @ParameterizedTest
    @MethodSource("alerts")
    @DisplayName("gets alerts that lead to what to do, and that somebody tested: ")
    void alert(String name) throws IOException {
        String rule = alerts.substring(alerts.indexOf("- alert: " + name + "\n")).split("\n\n")[0];

        assertThat(rule).containsPattern("severity: (critical|warning),")
                .contains("summary: ", "/ops/docs/RUNBOOKS.md#" + name.toLowerCase(Locale.ROOT));
        assertThat(Files.readString(DEPLOY.resolve("prometheus/alerts.test.yml"))).contains(name);
    }

    static Stream<Path> dashboards() throws IOException {
        try (Stream<Path> dashboards = Files.list(DEPLOY.resolve("grafana/dashboards"))) {
            return dashboards.sorted().toList().stream();
        }
    }

    static Stream<Path> readers() throws IOException {
        return Stream.concat(dashboards(), Stream.of(DEPLOY.resolve("prometheus/alerts.yml")));
    }

    /**
     * A name that is wrong shows nothing, and an alert that looks at it is quiet forever.
     */
    @ParameterizedTest
    @MethodSource("readers")
    @DisplayName("sees metrics and events of Janus that exist: ")
    void metrics(Path file) throws IOException {
        String guide = Files.readString(OPS.resolve("docs/OBSERVABILITY.md"));
        String events = Files.readString(Path.of("docs/EVENTS.md"));
        String text = Files.readString(file);

        assertThat(all(METRIC, text))
                .map(metric -> metric.replaceFirst("_seconds_(count|sum|max|bucket)$", "_seconds"))
                .allSatisfy(metric -> assertThat(guide).contains("`" + metric + "`"));
        assertThat(all(EVENTS, text)).flatMap(types -> List.of(types.split("\\|")))
                .allSatisfy(type -> assertThat(events).contains("org.janus." + type));
    }

    @ParameterizedTest
    @MethodSource("dashboards")
    @DisplayName("finds each dashboard in the guide: ")
    void dashboard(Path file) throws IOException {
        String title = new ObjectMapper().readTree(file.toFile()).get("title").asText();

        assertThat(Files.readString(OPS.resolve("docs/OBSERVABILITY.md"))).contains("| " + title + " ");
    }

    /**
     * Nobody hears about an exporter that has another name in the alerts than in the settings.
     */
    @Test
    @DisplayName("hears about everything that Prometheus looks at")
    void jobs() throws IOException {
        List<String> looksAt = all(JOB, Files.readString(DEPLOY.resolve("prometheus/prometheus.yml")));

        assertThat(looksAt).hasSizeGreaterThan(5).allSatisfy(job ->
                assertThat(alerts).containsPattern("job=~?\"[^\"]*\\b" + job + "\\b"));
        assertThat(all(LABEL, alerts)).flatMap(jobs -> List.of(jobs.split("\\|"))).isSubsetOf(looksAt);
    }

    @ParameterizedTest
    @CsvSource({"prometheus, /prometheus", "alertmanager, /alertmanager", "grafana, /var/lib/grafana", "loki, /loki",
            "tempo, /var/tempo"})
    @DisplayName("does not lose what {0} remembers when it starts again")
    void remembers(String service, String folder) throws IOException {
        String compose = Files.readString(OPS.resolve("docker/compose.observability.yaml"));

        assertThat(compose).contains("      - " + service + ":" + folder + "\n").contains("\n  " + service + ":\n");
    }
}
