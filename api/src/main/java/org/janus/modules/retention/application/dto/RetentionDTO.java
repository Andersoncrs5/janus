package org.janus.modules.retention.application.dto;

/**
 * @param minimumDays  nobody may choose less
 * @param isCustomized whether an operator chose it. Otherwise it is as the settings say
 */
public record RetentionDTO(
        String history,
        boolean deletesOld,
        int keepForDays,
        int minimumDays,
        boolean isCustomized,
        long version
) {
}
