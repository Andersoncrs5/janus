package org.janus.modules.activity.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.QueryParam;
import lombok.Getter;
import lombok.Setter;
import org.janus.modules.activity.domain.request.RequestRecordFilter;
import org.janus.shared.domain.base.FilterBaseDTO;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
public class RequestFilterDTO {

    @QueryParam("actorId")
    private UUID actorId;

    @QueryParam("credentialId")
    private UUID credentialId;

    /**
     * The user in whose place an operator asked for it.
     */
    @QueryParam("actingAs")
    private UUID actingAs;

    @QueryParam("method")
    private String method;

    /**
     * The whole path, or how it starts and then a {@code *}, such as {@code /v1/role/*}.
     */
    @QueryParam("path")
    private String path;

    /**
     * One status, or all that start like that, such as {@code 5xx}.
     */
    @Pattern(regexp = "[1-5](\\d\\d|xx)", message = "Use a status such as 404 or 5xx")
    @QueryParam("status")
    private String status;

    @QueryParam("ipAddress")
    private String ipAddress;

    @QueryParam("traceId")
    private String traceId;

    @QueryParam("from")
    private OffsetDateTime from;

    @QueryParam("to")
    private OffsetDateTime to;

    @Min(1)
    @QueryParam("before")
    private Long before;

    @Min(1)
    @Max(FilterBaseDTO.MAX_SIZE)
    @DefaultValue("20")
    @QueryParam("size")
    private int size;

    public RequestRecordFilter toFilter() {
        return RequestRecordFilter.builder()
                .actorId(actorId)
                .credentialId(credentialId)
                .actingAs(actingAs)
                .method(method)
                .path(path)
                .minStatus(status == null ? null : Integer.valueOf(status.replace("x", "0")))
                .maxStatus(status == null ? null : Integer.valueOf(status.replace("x", "9")))
                .ipAddress(ipAddress)
                .traceId(traceId)
                .from(from)
                .to(to)
                .build();
    }
}
