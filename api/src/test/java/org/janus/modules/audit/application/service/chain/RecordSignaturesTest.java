package org.janus.modules.audit.application.service.chain;

import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("RecordSignatures")
class RecordSignaturesTest {

    private final RecordSignatures signatures = AuditSamples.signatures();

    @Test
    @DisplayName("know the records that the application wrote, wherever they are in the database")
    void right() {
        AuditRecord record = AuditSamples.record().build();
        SignedRecord signed = signatures.sign(record);

        assertThat(signatures.isRight(signed)).isTrue();
        assertThat(signed.record()).isSameAs(record);
        assertThat(signatures.isRight(new SignedRecord(AuditSamples.record().id(7L).build(), signed.signature())))
                .isTrue();
    }

    @Test
    @DisplayName("know the records that somebody else wrote or changed")
    void wrong() {
        AuditRecord record = AuditSamples.record().build();
        String signature = signatures.sign(record).signature();

        assertThat(signatures.isRight(new SignedRecord(record, null))).isFalse();
        assertThat(signatures.isRight(new SignedRecord(AuditSamples.record().subject("other").build(), signature)))
                .isFalse();
    }
}
