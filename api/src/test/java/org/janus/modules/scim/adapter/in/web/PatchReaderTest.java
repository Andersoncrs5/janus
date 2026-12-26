package org.janus.modules.scim.adapter.in.web;

import org.janus.modules.scim.domain.patch.PatchAction;
import org.janus.modules.scim.domain.patch.PatchOperation;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("The body of a PATCH")
class PatchReaderTest {

    @Test
    @DisplayName("has operations, whatever the capital letters of the names")
    void reads() {
        Result<List<PatchOperation>> operations = PatchReader.read(Map.of("operations", List.of(
                Map.of("OP", "Replace", "Path", "active", "Value", "False"),
                Map.of("op", "add", "value", Map.of("displayName", "Ana")))));

        assertThat(operations.getData()).containsExactly(
                new PatchOperation(PatchAction.REPLACE, "active", "False"),
                new PatchOperation(PatchAction.ADD, null, Map.of("displayName", "Ana")));
    }

    static Stream<Arguments> invalid() {
        Map<String, Object> fine = Map.of("op", "remove", "path", "active");
        return Stream.of(
                argumentSet("without operations", Map.of(), "invalidSyntax"),
                argumentSet("with no operation", Map.of("Operations", List.of()), "invalidSyntax"),
                argumentSet("with something else than a list", Map.of("Operations", fine), "invalidSyntax"),
                argumentSet("with too many", Map.of("Operations", Collections.nCopies(1001, fine)), "invalidSyntax"),
                argumentSet("with a text for an operation", Map.of("Operations", List.of("x")), "invalidSyntax"),
                argumentSet("without what to do", Map.of("Operations", List.of(Map.of("path", "x"))), "invalidSyntax"),
                argumentSet("with something else to do",
                        Map.of("Operations", List.of(Map.of("op", "move"))), "invalidSyntax"),
                argumentSet("with a number for a path",
                        Map.of("Operations", List.of(Map.of("op", "add", "path", 1))), "invalidPath"),
                argumentSet("with a path that never ends",
                        Map.of("Operations", List.of(Map.of("op", "add", "path", "x".repeat(1001)))), "invalidPath"));
    }

    @ParameterizedTest
    @MethodSource("invalid")
    @DisplayName("is not one ")
    void refuses(Map<String, Object> body, String problem) {
        assertThat(PatchReader.read(body)).returns(400, Result::getStatus).returns(problem, Result::getCode);
    }
}
