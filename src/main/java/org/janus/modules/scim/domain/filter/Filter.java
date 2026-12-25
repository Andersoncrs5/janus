package org.janus.modules.scim.domain.filter;

import org.janus.modules.scim.domain.schema.Attribute;
import org.janus.modules.scim.domain.schema.AttributePath;

/**
 * What somebody looks for, such as {@code userName eq "ana@example.com" and active eq true}.
 */
public sealed interface Filter {

    record And(Filter left, Filter right) implements Filter {
    }

    record Or(Filter left, Filter right) implements Filter {
    }

    record Not(Filter filter) implements Filter {
    }

    /**
     * @param value a {@link String}, a {@link Boolean} or an {@link java.time.OffsetDateTime}, as the attribute is
     */
    record Comparison(AttributePath path, Operator operator, Object value) implements Filter {
    }

    record Present(AttributePath path) implements Filter {
    }

    /**
     * One of the values of an attribute, and always the same one, is what the filter says.
     *
     * @param filter about the parts of the attribute
     */
    record Any(Attribute attribute, Filter filter) implements Filter {
    }
}
