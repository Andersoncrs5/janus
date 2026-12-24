package org.janus.modules.reliability.application.dto.inbox;

import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.janus.shared.domain.base.FilterBaseDTO;
import org.janus.shared.domain.enums.InboxStatusEnum;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InboxFilterDTO extends FilterBaseDTO {

    @QueryParam("messageKey")
    private String messageKey;

    @QueryParam("consumerGroup")
    private String consumerGroup;

    @QueryParam("status")
    private List<InboxStatusEnum> status;

    @QueryParam("responsePayload")
    private String responsePayload;

    @QueryParam("responseCodeMin")
    private Integer responseCodeMin;

    @QueryParam("responseCodeMax")
    private Integer responseCodeMax;

    @QueryParam("orders")
    private List<InboxOrder> orders = List.of(InboxOrder.CREATED_AT);
}
