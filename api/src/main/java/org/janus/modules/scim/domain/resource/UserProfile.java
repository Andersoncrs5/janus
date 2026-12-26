package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import org.janus.shared.domain.validations.NullOrNotBlank;
import org.janus.shared.domain.validations.SingleLine;

/**
 * What the other system says about a user.
 *
 * @param userName how the other system calls the user, which may be another address than the e-mail
 * @param fullName {@code null} when the other system says nothing about it
 */
@Builder(toBuilder = true)
public record UserProfile(
        @NotBlank @Size(max = 320) @SingleLine String userName,
        @NotBlank @Email @Size(max = 320) @SingleLine String email,
        @NullOrNotBlank @Size(max = 255) @SingleLine @Nullable String externalId,
        @NullOrNotBlank @Size(max = 150) @SingleLine @Nullable String fullName,
        @NullOrNotBlank @Size(max = 150) @SingleLine @Nullable String givenName,
        @NullOrNotBlank @Size(max = 150) @SingleLine @Nullable String familyName,
        boolean active
) {

    /**
     * @return whether the user has no e-mail besides the name, so that both change together
     */
    public boolean isNamedByEmail() {
        return userName.equalsIgnoreCase(email);
    }
}
