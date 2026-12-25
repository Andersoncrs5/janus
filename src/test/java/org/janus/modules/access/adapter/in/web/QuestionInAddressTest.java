package org.janus.modules.access.adapter.in.web;

import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.MultivaluedMap;
import org.janus.modules.access.domain.AccessQuestion;
import org.janus.modules.access.domain.Match;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("Question in an address")
class QuestionInAddressTest {

    private static Result<AccessQuestion> read(Map<String, List<String>> parameters) {
        MultivaluedMap<String, String> query = new MultivaluedHashMap<>();
        query.putAll(parameters);
        return QuestionInAddress.read(query);
    }

    @Test
    @DisplayName("asks for every role and permission in it, and leaves the audience to others")
    void reads() {
        assertThat(read(Map.of("role", List.of("admin", "support"), "permission", List.of("orders:read"),
                "match", List.of("ANY"), "audience", List.of("orders-api"))).getData())
                .isEqualTo(new AccessQuestion(Set.of("admin", "support"), Set.of("orders:read"), Match.ANY));
        assertThat(read(Map.of()).getData()).isEqualTo(new AccessQuestion(Set.of(), Set.of(), Match.ALL));
    }

    static Stream<Arguments> mistakes() {
        return Stream.of(
                argumentSet("a name that does not exist", "permision", "users:delete", "does not exist"),
                argumentSet("an empty permission", "permission", "", "must not be blank"),
                argumentSet("a role of spaces", "role", " ", "must not be blank"),
                argumentSet("another match", "match", "any", "must be ALL or ANY"));
    }

    @ParameterizedTest
    @MethodSource("mistakes")
    @DisplayName("is refused with")
    void refuses(String name, String value, String problem) {
        assertThat(read(Map.of(name, List.of(value))))
                .returns(400, Result::getStatus)
                .returns(List.of(new FieldError(name, problem)), Result::getFieldErrors);
    }
}
