package org.janus.modules.reliability.application.dto.inbox;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.QueryParam;
import lombok.Getter;
import lombok.Setter;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.shared.domain.base.FilterBaseDTO;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
public class InboxFilterDTO {

    @QueryParam("senderId")
    private UUID senderId;

    @QueryParam("messageId")
    private String messageId;

    @QueryParam("type")
    private String type;

    @QueryParam("status")
    private InboxStatus status;

    @QueryParam("receivedAtFrom")
    private OffsetDateTime receivedAtFrom;

    @QueryParam("receivedAtTo")
    private OffsetDateTime receivedAtTo;

    @Min(0)
    @QueryParam("page")
    private int page;

    @Min(1)
    @Max(FilterBaseDTO.MAX_SIZE)
    @QueryParam("size")
    @DefaultValue("20")
    private int size = 20;
}
