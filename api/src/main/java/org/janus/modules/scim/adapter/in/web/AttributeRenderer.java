package org.janus.modules.scim.adapter.in.web;

import org.janus.modules.scim.domain.schema.Attribute;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Describes an attribute as in RFC 7643, section 7.
 */
final class AttributeRenderer {

    private AttributeRenderer() {
    }

    static Map<String, Object> render(Attribute attribute) {
        Map<String, Object> description = new LinkedHashMap<>();
        description.put("name", attribute.name());
        description.put("type", attribute.type().getValue());
        description.put("multiValued", attribute.multiValued());
        description.put("description", attribute.description());
        description.put("required", attribute.required());
        description.put("caseExact", attribute.caseExact());
        description.put("mutability", attribute.mutability().getValue());
        description.put("returned", attribute.returned().getValue());
        description.put("uniqueness", attribute.unique() ? "server" : "none");
        put(description, "canonicalValues", attribute.canonicalValues());
        put(description, "referenceTypes", attribute.referenceTypes());
        put(description, "subAttributes", attribute.parts().stream().map(AttributeRenderer::render).toList());
        return description;
    }

    private static void put(Map<String, Object> description, String name, List<?> values) {
        if (!values.isEmpty()) {
            description.put(name, values);
        }
    }
}
