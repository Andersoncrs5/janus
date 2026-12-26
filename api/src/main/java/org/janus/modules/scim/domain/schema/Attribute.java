package org.janus.modules.scim.domain.schema;

import lombok.Builder;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a system may say about a resource (RFC 7643, section 7). The names count whatever their capital letters are.
 *
 * @param parts what a complex attribute has inside
 */
@Builder
public record Attribute(
        String name,
        String description,
        AttributeType type,
        boolean multiValued,
        boolean required,
        boolean caseExact,
        boolean unique,
        Mutability mutability,
        Returned returned,
        List<String> canonicalValues,
        List<String> referenceTypes,
        List<Attribute> parts
) {

    /**
     * What a value of many is about, when nobody says which part.
     */
    public static final String VALUE = "value";

    public Attribute {
        type = Objects.requireNonNullElse(type, AttributeType.STRING);
        mutability = Objects.requireNonNullElse(mutability, Mutability.READ_WRITE);
        returned = Objects.requireNonNullElse(returned, Returned.DEFAULT);
        canonicalValues = canonicalValues == null ? List.of() : List.copyOf(canonicalValues);
        referenceTypes = referenceTypes == null ? List.of() : List.copyOf(referenceTypes);
        parts = parts == null ? List.of() : List.copyOf(parts);
    }

    public static AttributeBuilder text(String name, String description) {
        return builder().name(name).description(description);
    }

    public static AttributeBuilder of(AttributeType type, String name, String description) {
        return text(name, description).type(type);
    }

    public static AttributeBuilder complex(String name, String description, Attribute... parts) {
        return of(AttributeType.COMPLEX, name, description).parts(List.of(parts));
    }

    public Optional<Attribute> part(String wanted) {
        return find(parts, wanted);
    }

    public boolean isComplex() {
        return type == AttributeType.COMPLEX;
    }

    public boolean isReadOnly() {
        return mutability == Mutability.READ_ONLY;
    }

    static Optional<Attribute> find(List<Attribute> attributes, String wanted) {
        return attributes.stream().filter(attribute -> attribute.name().equalsIgnoreCase(wanted)).findFirst();
    }
}
