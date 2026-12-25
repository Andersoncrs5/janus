package org.janus.modules.scim.domain.schema;

import jakarta.annotation.Nullable;

import java.util.Optional;

/**
 * Where a value is, such as {@code name.familyName}.
 *
 * @param part {@code null} when it is the whole attribute
 */
public record AttributePath(Attribute attribute, @Nullable Attribute part) {

    /**
     * @return what is there
     */
    public Attribute target() {
        return part == null ? attribute : part;
    }

    public String name() {
        return part == null ? attribute.name() : attribute.name() + "." + part.name();
    }

    /**
     * @return where the value itself is, for who names an attribute that has parts
     */
    public Optional<AttributePath> toValue() {
        return target().isComplex()
                ? target().part(Attribute.VALUE).map(value -> new AttributePath(attribute, value))
                : Optional.of(this);
    }
}
