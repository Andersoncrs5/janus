package org.janus.modules.scim.domain.schema;

import java.util.List;
import java.util.Optional;

/**
 * Everything that Janus understands of a kind of resource.
 */
public record ResourceSchema(String id, String name, String description, List<Attribute> attributes) {

    private static final String URN = "urn:";

    /**
     * Every resource has these, so no schema mentions them.
     */
    private static final List<Attribute> COMMON = List.of(
            Attribute.text("id", "The resource in Janus").caseExact(true)
                    .mutability(Mutability.READ_ONLY).returned(Returned.ALWAYS).build(),
            Attribute.text("externalId", "The resource in the other system").caseExact(true).build(),
            Attribute.complex("meta", "About the resource itself",
                    Attribute.text("resourceType", "What it is").caseExact(true)
                            .mutability(Mutability.READ_ONLY).build(),
                    Attribute.of(AttributeType.DATE_TIME, "created", "When it came to Janus")
                            .mutability(Mutability.READ_ONLY).build(),
                    Attribute.of(AttributeType.DATE_TIME, "lastModified", "When it last changed")
                            .mutability(Mutability.READ_ONLY).build())
                    .mutability(Mutability.READ_ONLY).build());

    public Optional<Attribute> attribute(String wanted) {
        return Attribute.find(attributes, wanted).or(() -> Attribute.find(COMMON, wanted));
    }

    /**
     * @param text such as {@code name.familyName}, maybe with the id of the schema before it
     * @return nothing when it is about something that Janus does not know
     */
    public Optional<AttributePath> path(String text) {
        String[] names = withoutSchema(text).split("\\.", -1);
        return attribute(names[0]).flatMap(attribute -> switch (names.length) {
            case 1 -> Optional.of(new AttributePath(attribute, null));
            case 2 -> attribute.part(names[1]).map(part -> new AttributePath(attribute, part));
            default -> Optional.empty();
        });
    }

    private String withoutSchema(String text) {
        String prefix = id + ":";
        return text.regionMatches(true, 0, URN, 0, URN.length())
                && text.regionMatches(true, 0, prefix, 0, prefix.length())
                ? text.substring(prefix.length())
                : text;
    }
}
