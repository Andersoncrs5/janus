package org.janus.modules.apikey.application.dto.key;

import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.FilterBaseDTO;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ApiKeyFilterDTO extends FilterBaseDTO {

    @QueryParam("userId")
    private UUID userId;

    @QueryParam("name")
    private String name;

    /**
     * How the key starts, to find out whose is a key that appeared in the wrong place.
     */
    @QueryParam("start")
    private String start;

    @QueryParam("permission")
    private String permission;

    @QueryParam("includeExpired")
    private Boolean includeExpired;

    @QueryParam("expiresAtFrom")
    private OffsetDateTime expiresAtFrom;

    @QueryParam("expiresAtTo")
    private OffsetDateTime expiresAtTo;

    /**
     * Also finds the keys that nobody ever used.
     */
    @QueryParam("notUsedSince")
    private OffsetDateTime notUsedSince;

    @QueryParam("orders")
    @Builder.Default
    private List<ApiKeyOrder> orders = List.of(ApiKeyOrder.CREATED_AT);
}
