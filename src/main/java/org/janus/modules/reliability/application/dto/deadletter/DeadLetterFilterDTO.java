package org.janus.modules.reliability.application.dto.deadletter;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.QueryParam;
import lombok.Getter;
import lombok.Setter;
import org.janus.shared.domain.base.FilterBaseDTO;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
public class DeadLetterFilterDTO {

    @QueryParam("id")
    private UUID id;

    @QueryParam("queue")
    private String queue;

    @QueryParam("type")
    private String type;

    @QueryParam("subject")
    private String subject;

    @QueryParam("diedAtFrom")
    private OffsetDateTime diedAtFrom;

    @QueryParam("diedAtTo")
    private OffsetDateTime diedAtTo;

    @Min(0)
    @QueryParam("page")
    private int page;

    @Min(1)
    @Max(FilterBaseDTO.MAX_SIZE)
    @QueryParam("size")
    @DefaultValue("20")
    private int size = 20;
}
