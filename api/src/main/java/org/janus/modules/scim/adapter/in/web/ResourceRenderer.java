package org.janus.modules.scim.adapter.in.web;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.scim.domain.resource.EntityTag;
import org.janus.modules.scim.domain.resource.Projection;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes resources as the protocol wants to see them.
 */
@ApplicationScoped
@RequiredArgsConstructor
class ResourceRenderer {

    private static final String META = "meta";
    private static final String VALUE = "value";

    /**
     * Attributes that name other resources, and of which kind these are.
     */
    private static final Map<String, ResourceType> LINKS =
            Map.of("groups", ResourceType.GROUP, "members", ResourceType.USER);

    private final PublicAddress address;

    Map<String, Object> render(Resource resource, Projection projection) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(Scim.SCHEMAS, List.of(resource.type().getSchema().id()));
        body.put("id", resource.id().toString());
        resource.attributes().forEach((name, value) -> body.put(name, LINKS.containsKey(name)
                ? withLinks(LINKS.get(name), (List<?>) value)
                : value));

        Map<String, Object> meta = Scim.meta(resource.type().getName(), locationOf(resource));
        meta.put("created", resource.createdAt());
        meta.put("lastModified", resource.updatedAt());
        meta.put("version", EntityTag.of(resource.version()));
        body.put(META, meta);
        return projection.of(body);
    }

    private List<Map<String, Object>> withLinks(ResourceType type, List<?> values) {
        return values.stream().map(value -> {
            Map<String, Object> link = new LinkedHashMap<>();
            ((Map<?, ?>) value).forEach((name, part) -> link.put(name.toString(), part));
            link.put("$ref", locationOf(type, link.get(VALUE).toString()));
            return link;
        }).toList();
    }

    String locationOf(Resource resource) {
        return locationOf(resource.type(), resource.id().toString());
    }

    private String locationOf(ResourceType type, String id) {
        return address.of(Scim.PATH + "/" + type.getPath() + "/" + id);
    }
}
