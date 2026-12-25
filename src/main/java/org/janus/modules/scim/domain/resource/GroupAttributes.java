package org.janus.modules.scim.domain.resource;

import org.janus.modules.scim.domain.schema.Attribute;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.domain.result.Result;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A group of Janus in the words of the protocol, and the other way around.
 */
public final class GroupAttributes {

    private GroupAttributes() {
    }

    public static Map<String, Object> of(ProvisionedGroup group) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        if (group.externalId() != null) {
            attributes.put("externalId", group.externalId());
        }
        attributes.put("displayName", group.name());
        if (group.members() != null && !group.members().isEmpty()) {
            attributes.put("members", group.members().stream()
                    .map(member -> Map.of("value", member.toString(), "type", ResourceType.USER.getName()))
                    .toList());
        }
        return attributes;
    }

    /**
     * @param given in the words of the schema
     * @return the ids of the members. There is a problem when one of them cannot be a user
     */
    public static Result<Set<UUID>> membersIn(Map<String, Object> given) {
        Set<UUID> members = new HashSet<>();
        if (given.get("members") instanceof List<?> several) {
            for (Object one : several) {
                Map<?, ?> member = (Map<?, ?>) one;
                if (ResourceType.GROUP.getName().equals(member.get("type"))) {
                    return ScimProblem.INVALID_VALUE.because("Only users can be in a group, and not other groups");
                }
                Optional<UUID> id = Ids.read(member.get(Attribute.VALUE));
                if (id.isEmpty()) {
                    return ScimProblem.INVALID_VALUE.because("There is no user " + member.get(Attribute.VALUE));
                }
                members.add(id.get());
            }
        }
        return Result.ok(members);
    }
}
