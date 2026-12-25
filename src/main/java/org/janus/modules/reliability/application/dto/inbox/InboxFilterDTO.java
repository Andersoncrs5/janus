package org.janus.modules.reliability.application.dto.inbox;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.shared.domain.filter.PageFilterDTO;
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
@SortableBy(InboxColumn.class)
public class InboxFilterDTO extends PageFilterDTO {

    @QueryParam("senderId")
    private @Nullable UUID senderId;

    @Size(max = 255)
    @QueryParam("messageId")
    private @Nullable String messageId;

    @Size(max = 150)
    @QueryParam("type")
    private @Nullable String type;

    @QueryParam("type_match")
    @Builder.Default
    private TextMatch typeMatch = TextMatch.EXACT;

    @Size(max = 255)
    @QueryParam("source")
    private @Nullable String source;

    @QueryParam("source_match")
    @Builder.Default
    private TextMatch sourceMatch = TextMatch.EXACT;

    @QueryParam("status")
    private @Nullable InboxStatus status;

    @Size(max = 100)
    @QueryParam("code")
    private @Nullable String code;

    @QueryParam("receivedAt_min")
    private @Nullable OffsetDateTime receivedAtMin;

    @QueryParam("receivedAt_max")
    private @Nullable OffsetDateTime receivedAtMax;

    @PositiveOrZero
    @QueryParam("waits_min")
    private @Nullable Integer waitsMin;

    @PositiveOrZero
    @QueryParam("waits_max")
    private @Nullable Integer waitsMax;

    @QueryParam("nextAttemptAt_min")
    private @Nullable OffsetDateTime nextAttemptAtMin;

    @QueryParam("nextAttemptAt_max")
    private @Nullable OffsetDateTime nextAttemptAtMax;
}
