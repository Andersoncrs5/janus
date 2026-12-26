package org.janus.modules.device.application.dto;

import jakarta.annotation.Nullable;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.filter.SortableBy;

import java.util.UUID;

/**
 * For who looks at the devices of everybody.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(DeviceColumn.class)
public class UserDeviceFilterDTO extends DeviceFilterDTO {

    @QueryParam("userId")
    private @Nullable UUID userId;
}
