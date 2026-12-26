package org.janus.modules.access.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.stream.Stream;

/**
 * @param allowed     the answer to the whole question
 * @param roles       which of the roles they have
 * @param permissions which of the permissions they have
 */
public record AccessAnswer(
        boolean allowed,
        SortedMap<String, Boolean> roles,
        SortedMap<String, Boolean> permissions,
        @JsonIgnore Match match
) {

    /**
     * @return what somebody who is not allowed needs, in words
     */
    public String missing() {
        List<String> missing = Stream.concat(
                missingIn(roles).map("the role "::concat),
                missingIn(permissions).map("the permission "::concat)).toList();
        if (missing.size() == 1) {
            return missing.getFirst();
        }
        return String.join(", ", missing.subList(0, missing.size() - 1))
                + (match == Match.ANY ? " or " : " and ") + missing.getLast();
    }

    private static Stream<String> missingIn(SortedMap<String, Boolean> answers) {
        return answers.entrySet().stream().filter(answer -> !answer.getValue()).map(Map.Entry::getKey);
    }
}
