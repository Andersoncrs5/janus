package org.janus.modules.audit.application.dto.record;

import jakarta.ws.rs.QueryParam;
import lombok.Getter;
import lombok.Setter;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.Outcome;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
public class AuditFilterDTO {

    /**
     * The whole name of an event, or how it starts and then a {@code *}, such as {@code user.*}.
     */
    @QueryParam("event")
    private String event;

    @QueryParam("outcome")
    private Outcome outcome;

    @QueryParam("actorId")
    private UUID actorId;

    /**
     * The user in whose place an operator did it.
     */
    @QueryParam("actingAs")
    private UUID actingAs;

    @QueryParam("subject")
    private String subject;

    @QueryParam("ipAddress")
    private String ipAddress;

    @QueryParam("from")
    private OffsetDateTime from;

    @QueryParam("to")
    private OffsetDateTime to;

    public AuditFilter toFilter() {
        return AuditFilter.builder()
                .event(event)
                .outcome(outcome)
                .actorId(actorId)
                .actingAs(actingAs)
                .subject(subject)
                .ipAddress(ipAddress)
                .from(from)
                .to(to)
                .build();
    }
}
