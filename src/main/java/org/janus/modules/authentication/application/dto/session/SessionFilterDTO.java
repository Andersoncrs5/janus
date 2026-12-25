package org.janus.modules.authentication.application.dto.session;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.filter.FilterBaseDTO;
import org.janus.shared.domain.filter.SortableBy;
import org.janus.shared.domain.filter.TextMatch;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(SessionColumn.class)
public class SessionFilterDTO extends FilterBaseDTO {

    @QueryParam("userId")
    private @Nullable UUID userId;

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

    /**
     * Who is in the session in the place of its user.
     */
    @QueryParam("operatorId")
    private @Nullable UUID operatorId;

    @QueryParam("deviceId")
    private @Nullable UUID deviceId;

    @QueryParam("isRevoked")
    private @Nullable Boolean isRevoked;

    /**
     * False leaves only the ones that still work.
     */
    @QueryParam("includeExpired")
    private @Nullable Boolean includeExpired;

    @QueryParam("expiresAt_min")
    private @Nullable OffsetDateTime expiresAtMin;

    @QueryParam("expiresAt_max")
    private @Nullable OffsetDateTime expiresAtMax;

    @QueryParam("lastUsedAt_min")
    private @Nullable OffsetDateTime lastUsedAtMin;

    @QueryParam("lastUsedAt_max")
    private @Nullable OffsetDateTime lastUsedAtMax;
}
