package org.janus.modules.apikey.application.dto.key;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.NetworkConstraint;
import org.janus.shared.domain.validations.SingleLine;
import org.janus.shared.domain.validations.WithinYears;

import java.time.OffsetDateTime;
import java.util.Set;

/**
 * @param permissions slugs of the permissions, which the owner has to have too
 * @param networks    addresses and networks from which it works. Everywhere, when there are none here
 * @param expiresAt   when it stops working. After a while that the application chooses, when there is none here
 */
public record CreateApiKeyDTO(
        @NotBlank @Size(max = 100) @SingleLine String name,
        @NotEmpty @Size(max = 200) Set<@NotBlank @Size(max = 150) String> permissions,
        @Size(max = 50) Set<@NotNull @Size(max = 50) @NetworkConstraint String> networks,
        @Future @WithinYears(100) OffsetDateTime expiresAt
) {
}
