package org.janus.modules.job.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.QueryParam;
import lombok.Getter;
import lombok.Setter;
import org.janus.modules.job.domain.RunStatus;
import org.janus.shared.domain.base.FilterBaseDTO;

@Getter
@Setter
public class JobRunFilterDTO {

    @QueryParam("status")
    private RunStatus status;

    @Min(0)
    @QueryParam("page")
    private int page;

    @Min(1)
    @Max(FilterBaseDTO.MAX_SIZE)
    @QueryParam("size")
    @DefaultValue("20")
    private int size = 20;
}
