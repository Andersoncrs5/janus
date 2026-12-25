package org.janus.modules.identity.application.dto.personal;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything that Janus knows about a user.
 */
public record PersonalDataDTO(
        UUID userId,
        OffsetDateTime copiedAt,
        Map<String, List<Map<String, Object>>> data,
        List<String> incomplete
) {
}
