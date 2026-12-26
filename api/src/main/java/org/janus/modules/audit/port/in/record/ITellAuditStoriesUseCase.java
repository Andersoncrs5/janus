package org.janus.modules.audit.port.in.record;

import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.Refusal;

/**
 * Tells what a record says in one sentence for people: who did what to whom.
 * <p>
 * Nothing keeps the sentences. They come from the record, which has everything and never changes, so an old record gets
 * a better sentence too.
 */
public interface ITellAuditStoriesUseCase {

    String tell(AuditRecord record);

    String tell(DomainEvent event, Provenance provenance);

    String tell(Refusal refusal, Provenance provenance);
}
