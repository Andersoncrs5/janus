package org.janus.modules.authorization.application.dto.group;

import org.janus.modules.authorization.domain.group.GroupName;

import java.util.List;
import java.util.UUID;

public record GroupsOfUserDTO(UUID userId, List<GroupName> groups) {
}
