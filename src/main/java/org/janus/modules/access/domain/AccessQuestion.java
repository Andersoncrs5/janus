package org.janus.modules.access.domain;

import java.util.List;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Whether somebody has these roles and permissions.
 *
 * @param roles       by their slug
 * @param permissions by their slug
 * @param match       {@code null} means {@link Match#ALL}
 */
public record AccessQuestion(Set<String> roles, Set<String> permissions, Match match) {

    public AccessQuestion {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
        match = match == null ? Match.ALL : match;
    }

    /**
     * @param hasRoles       the roles of who it is about
     * @param hasPermissions the permissions of who it is about
     */
    public AccessAnswer ask(Set<String> hasRoles, Set<String> hasPermissions) {
        SortedMap<String, Boolean> aboutRoles = compare(roles, hasRoles);
        SortedMap<String, Boolean> aboutPermissions = compare(permissions, hasPermissions);
        List<Boolean> all = Stream.of(aboutRoles, aboutPermissions).flatMap(about -> about.values().stream()).toList();
        boolean allowed = all.isEmpty() || (match == Match.ANY ? all.contains(true) : !all.contains(false));
        return new AccessAnswer(allowed, aboutRoles, aboutPermissions, match);
    }

    private static SortedMap<String, Boolean> compare(Set<String> wanted, Set<String> existing) {
        SortedMap<String, Boolean> answers = new TreeMap<>();
        wanted.forEach(slug -> answers.put(slug, existing.contains(slug)));
        return answers;
    }
}
