package org.janus.modules.identity.application.dto.user;

import org.janus.shared.domain.validations.NullOrNotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class CreateUserDTO {
    @NotBlank
    @Email
    @Size(max = 320)
    private String email;

    @Pattern(regexp = "\\S+", message = "must not be empty or have spaces")
    @Size(max = 100)
    private String username;

    @NullOrNotBlank
    @Size(max = 150)
    private String fullName;


    @NotBlank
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