package org.janus.modules.audit.domain.record;

import jakarta.annotation.Nullable;

import java.util.List;

/**
 * Some of the records that somebody looks for.
 *
 * @param next the id to ask for the ones that come after these, {@code null} when there are none
 */
public record AuditPage(List<AuditRecord> records, @Nullable Long next) {
}
