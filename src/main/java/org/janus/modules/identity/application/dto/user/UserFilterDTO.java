package org.janus.modules.identity.application.dto.user;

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

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class UserFilterDTO extends FilterBaseDTO {

    @QueryParam("email")
    private String email;

    @QueryParam("username")
    private String username;

    @QueryParam("fullName")
    private String fullName;

    @QueryParam("isEmailVerified")
    private Boolean isEmailVerified;

    @QueryParam("lastLoginAtFrom")
    private OffsetDateTime lastLoginAtFrom;

    @QueryParam("lastLoginAtTo")
    private OffsetDateTime lastLoginAtTo;

    @QueryParam("isActive")
    @Builder.Default
    private Boolean isActive = true;

    @QueryParam("orders")
    @Builder.Default
    private List<UserOrder> orders = List.of(UserOrder.CREATED_AT);

    public Boolean getEmailVerified() {
        return isEmailVerified;
    }

    public void setEmailVerified(Boolean emailVerified) {
        isEmailVerified = emailVerified;
    }

    public Boolean getActive() {
        return isActive;
    }

    public void setActive(Boolean active) {
        isActive = active;
    }
}
