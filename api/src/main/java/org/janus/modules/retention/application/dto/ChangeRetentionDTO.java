package org.janus.modules.retention.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * What does not come stays as it is.
 *
 * @param deletesOld  whether what is old may go away. With {@code false} all of it stays
 * @param keepForDays how many days it stays before that
 */
public record ChangeRetentionDTO(@Nullable Boolean deletesOld, @Nullable @Min(1) @Max(36_500) Integer keepForDays) {
}
