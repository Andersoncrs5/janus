package org.janus.modules.job.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param cron with seconds, such as {@code 0 20 3 * * ?} for every day at 03:20
 */
public record ScheduleDTO(@NotBlank @Size(max = 100) String cron) {
}
