package org.janus.modules.identity.application.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import org.janus.shared.domain.validations.NullOrNotBlank;
import org.janus.shared.domain.validations.SingleLine;
import org.janus.shared.domain.validations.Username;

@Getter
@Setter
@Builder
public class CreateUserDTO {
    @NotBlank
    @Email
    @Size(max = 320)
    @SingleLine
    private String email;

    @Username
    private String username;

    @NullOrNotBlank
    @Size(max = 150)
    @SingleLine
    private String fullName;


    /**
     * Without it, the user gets a link by e-mail to choose one.
     */
    @NullOrNotBlank
    @Size(max = 128)
    private String password;

    public CreateUserDTO() {
    }

    public CreateUserDTO(String email, String username, String fullName, String password) {
        this.email = email;
        this.username = username;
        this.fullName = fullName;
        this.password = password;
    }
}
