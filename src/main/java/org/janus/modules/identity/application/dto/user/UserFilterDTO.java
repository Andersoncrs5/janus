package org.janus.modules.identity.application.dto.user;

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

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(UserColumn.class)
public class UserFilterDTO extends FilterBaseDTO {

    @Size(max = 320)
    @QueryParam("email")
    private @Nullable String email;

    @QueryParam("email_match")
    @Builder.Default
    private TextMatch emailMatch = TextMatch.CONTAINS;

    @Size(max = 100)
    @QueryParam("username")
    private @Nullable String username;

    @QueryParam("username_match")
    @Builder.Default
    private TextMatch usernameMatch = TextMatch.CONTAINS;

    @Size(max = 150)
    @QueryParam("fullName")
    private @Nullable String fullName;

    @QueryParam("fullName_match")
    @Builder.Default
    private TextMatch fullNameMatch = TextMatch.CONTAINS;

    @QueryParam("isEmailVerified")
    private @Nullable Boolean isEmailVerified;

    @QueryParam("lastLoginAt_min")
    private @Nullable OffsetDateTime lastLoginAtMin;

    @QueryParam("lastLoginAt_max")
    private @Nullable OffsetDateTime lastLoginAtMax;

    /**
     * The ones that may not log in are only there when somebody asks for them.
     */
    @QueryParam("isActive")
    @Builder.Default
    private @Nullable Boolean isActive = true;
}
