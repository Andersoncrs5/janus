package org.janus.modules.mfa.application.dto.factor;

import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.NullOrNotBlank;
import org.janus.shared.domain.validations.SingleLine;

/**
 * @param friendlyName what the user calls the device of the app
 */
public record EnrollDTO(
        @NullOrNotBlank
        @Size(max = 100)
        @SingleLine
        String friendlyName
) {
}
