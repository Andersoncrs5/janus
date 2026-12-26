package org.janus.shared.infrastructure.persistence.query;

import java.util.List;

/**
 * SQL text and the values bound to its placeholders, in order.
 */
public record SqlStatement(String sql, List<Object> parameters) {
}
