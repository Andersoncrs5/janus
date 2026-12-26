package org.janus.modules.audit;

import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Who gets an exported file can check it with a small script, which has to know the records as well as Janus does.
 */
@Tag("unit")
@DisplayName("The script that checks an exported file")
class CheckAuditLogScriptTest {

    @TempDir
    Path folder;

    private final List<ChainedRecord> chain = AuditSamples.chain("door.opened", "bell.rang — \"três\"\n vezes", "door.closed");

    @BeforeAll
    static void needsPython() {
        assumeTrue(run("python3", "--version").status() == 0, "There is no Python here");
    }

    private record Answer(int status, String text) {
    }

    private static Answer run(String... command) {
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return new Answer(process.waitFor(), text.strip());
        } catch (IOException | InterruptedException e) {
            return new Answer(-1, e.toString());
        }
    }

    private Answer check(List<String> lines, String... options) throws IOException {
        Path file = Files.write(folder.resolve("audit-log.ndjson"), lines);
        return run(Stream.concat(Stream.of("python3", "../ops/scripts/check-audit-log.py", file.toString()), Stream.of(options))
                .toArray(String[]::new));
    }

    private List<String> lines() {
        return chain.stream().map(ChainedRecord::toJson).collect(Collectors.toCollection(ArrayList::new));
    }

    @Test
    @DisplayName("agrees with what Janus wrote")
    void right() throws IOException {
        assertThat(check(lines())).isEqualTo(new Answer(0,
                "The 3 records are right. The last one, 3, has the hash " + chain.getLast().hash()));
    }

    @Test
    @DisplayName("finds a record that changed")
    void changed() throws IOException {
        List<String> lines = lines();
        lines.set(1, lines.get(1).replace("bell.rang", "door.opened"));

        assertThat(check(lines)).isEqualTo(new Answer(1, "The record 2 was changed"));
    }

    @Test
    @DisplayName("finds a record that changed together with its hash, because the next one has the other hash")
    void changedWithHash() throws IOException {
        List<String> lines = lines();
        SignedRecord another = AuditSamples.signed("nothing.happened");
        lines.set(1, ChainedRecord.after(chain.getFirst().place(), another).toJson());

        assertThat(check(lines)).isEqualTo(new Answer(1, "The record 3 does not follow the one before it"));
    }

    @Test
    @DisplayName("finds a record that is not there, unless the export had a filter")
    void missing() throws IOException {
        List<String> lines = lines();
        lines.remove(1);

        assertThat(check(lines)).isEqualTo(new Answer(1, "Records are missing between 1 and 3"));
        assertThat(check(lines, "--filtered")).returns(0, Answer::status);
    }

    @Test
    @DisplayName("finds records that are not in their order")
    void order() throws IOException {
        List<String> lines = lines();
        Collections.swap(lines, 0, 1);

        assertThat(check(lines)).returns(1, Answer::status)
                .extracting(Answer::text, STRING).contains("The record 1 is not in its place");
    }

    @Test
    @DisplayName("has nothing to say about a file without records")
    void empty() throws IOException {
        assertThat(check(List.of())).isEqualTo(new Answer(1, "The file has no records"));
    }

    @Test
    @DisplayName("says when the file is something else")
    void anotherFile() throws IOException {
        List<String> lines = lines();
        lines.add("position,occurredAt,event");

        assertThat(check(lines)).isEqualTo(new Answer(1, "The line 4 is not a record in the format ndjson"));
    }
}
