package org.janus.modules.scim.adapter.out.persistence;

import java.util.Map;

import static java.util.Map.entry;

/**
 * Where the attributes of a resource are in its view.
 *
 * @param columns  by the name of the attribute. A column may be an expression, but never something that a client wrote
 * @param lookups  how an index finds one value, for what other systems ask about all the time. Each {@code ?} is it
 * @param children by the name of an attribute that a resource has many of
 */
record ResourceColumns(
        String view,
        Map<String, String> columns,
        Map<String, String> lookups,
        Map<String, Children> children
) {

    /**
     * What a resource has many of.
     *
     * @param source  the tables, with the condition that finds the rows of the resource
     * @param columns by the name of the part
     */
    record Children(String source, Map<String, String> columns) {
    }

    static final ResourceColumns USERS = new ResourceColumns("scim_user_resources", Map.ofEntries(
            entry("id", "id"),
            entry("externalId", "external_id"),
            entry("userName", "user_name"),
            entry("displayName", "full_name"),
            entry("name.formatted", "full_name"),
            entry("name.givenName", "given_name"),
            entry("name.familyName", "family_name"),
            entry("active", "is_active"),
            entry("emails.value", "email"),
            entry("emails.type", "'work'"),
            entry("emails.primary", "TRUE"),
            entry("meta.resourceType", "'User'"),
            entry("meta.created", "created_at"),
            entry("meta.lastModified", "updated_at")),
            Map.of("userName", """
                    id IN (SELECT user_id FROM scim_users WHERE LOWER(user_name) = LOWER(?)
                    UNION ALL
                    SELECT u.id FROM users u WHERE u.email = LOWER(?) AND u.deleted_at IS NULL
                    AND NOT EXISTS (SELECT 1 FROM scim_users s WHERE s.user_id = u.id))""",
                    "emails.value", "email = LOWER(?)"),
            Map.of("groups", new Children("""
                    group_members m JOIN scim_group_resources g ON g.id = m.group_id
                    WHERE m.user_id = scim_user_resources.id""", Map.of("value", "g.id", "display", "g.name"))));

    static final ResourceColumns GROUPS = new ResourceColumns("scim_group_resources", Map.of(
            "id", "id",
            "externalId", "external_id",
            "displayName", "name",
            "meta.resourceType", "'Group'",
            "meta.created", "created_at",
            "meta.lastModified", "updated_at"),
            Map.of(),
            Map.of("members", new Children("group_members m WHERE m.group_id = scim_group_resources.id",
                    Map.of("value", "m.user_id", "type", "'User'"))));
}
