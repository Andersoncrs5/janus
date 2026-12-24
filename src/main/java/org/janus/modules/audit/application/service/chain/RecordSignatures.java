package org.janus.modules.audit.application.service.chain;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.AuditText;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.shared.domain.security.SignaturePort;

@ApplicationScoped
@RequiredArgsConstructor
public class RecordSignatures {

    private static final String PURPOSE = "audit-record";

    private final SignaturePort signer;

    public SignedRecord sign(AuditRecord record) {
        return new SignedRecord(record, signer.sign(AuditText.of(record), PURPOSE));
    }

    public boolean isRight(SignedRecord signed) {
        return signer.isRight(signed.signature(), AuditText.of(signed.record()), PURPOSE);
    }
}
