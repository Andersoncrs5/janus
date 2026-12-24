package org.janus.modules.audit;

import org.janus.modules.audit.application.service.chain.RecordSignatures;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.domain.record.Actor;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.shared.domain.security.SignaturePort;
import org.janus.shared.infrastructure.security.HmacSignatureAdapter;
import org.janus.support.TestKeys;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Records for the tests of the audit log.
 */
public final class AuditSamples {

    public static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T10:00:00.123456Z");

    private static final SignaturePort SIGNER = new HmacSignatureAdapter(TestKeys.of('a'));

    private AuditSamples() {
    }

    public static AuditRecord.AuditRecordBuilder record() {
        return AuditRecord.builder()
                .occurredAt(NOW)
                .event("door.opened")
                .outcome(Outcome.SUCCESS)
                .actor(new Actor(Actor.Type.SYSTEM, null, null))
                .data("{}");
    }

    public static RecordSignatures signatures() {
        return new RecordSignatures(SIGNER);
    }

    public static SignaturePort signer() {
        return SIGNER;
    }

    public static SignedRecord signed(String event) {
        return signatures().sign(record().event(event).build());
    }

    /**
     * @return one record for each event, each after the one before
     */
    public static List<ChainedRecord> chain(String... events) {
        List<ChainedRecord> chain = new ArrayList<>();
        ChainPlace last = ChainPlace.START;
        for (String event : events) {
            chain.add(ChainedRecord.after(last, signed(event)));
            last = chain.getLast().place();
        }
        return chain;
    }
}
