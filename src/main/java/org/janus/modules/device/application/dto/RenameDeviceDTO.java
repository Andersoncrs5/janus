package org.janus.modules.device.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.SingleLine;

public record RenameDeviceDTO(
        @NotBlank
        @Size(max = 100)
        @SingleLine
        String name
) {
}
