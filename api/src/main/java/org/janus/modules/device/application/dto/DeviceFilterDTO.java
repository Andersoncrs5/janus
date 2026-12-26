package org.janus.modules.device.application.dto;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.shared.domain.filter.FilterBaseDTO;
import org.janus.shared.domain.filter.SortableBy;
import org.janus.shared.domain.filter.TextMatch;

import java.time.OffsetDateTime;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(DeviceColumn.class)
public class DeviceFilterDTO extends FilterBaseDTO {

    @Size(max = 100)
    @QueryParam("name")
    private @Nullable String name;

    @QueryParam("name_match")
    @Builder.Default
    private TextMatch nameMatch = TextMatch.CONTAINS;

    @QueryParam("platform")
    private @Nullable DevicePlatform platform;

    @Size(max = 45)
    @QueryParam("ipAddress")
    private @Nullable String ipAddress;

    @QueryParam("ipAddress_match")
    @Builder.Default
    private TextMatch ipAddressMatch = TextMatch.CONTAINS;

    @Size(max = 512)
    @QueryParam("userAgent")
    private @Nullable String userAgent;

    @QueryParam("userAgent_match")
    @Builder.Default
    private TextMatch userAgentMatch = TextMatch.CONTAINS;

    @Parameter(description = "Whether a login with it needs no second factor right now")
    @QueryParam("isTrusted")
    private @Nullable Boolean isTrusted;

    @Parameter(description = "Whether it was thrown out")
    @QueryParam("isRevoked")
    private @Nullable Boolean isRevoked;

    @QueryParam("isSuspicious")
    private @Nullable Boolean isSuspicious;

    @QueryParam("lastSeenAt_min")
    private @Nullable OffsetDateTime lastSeenAtMin;

    @QueryParam("lastSeenAt_max")
    private @Nullable OffsetDateTime lastSeenAtMax;
}
