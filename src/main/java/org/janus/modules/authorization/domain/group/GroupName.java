package org.janus.modules.authorization.domain.group;

import java.util.UUID;

/**
 * What it takes to talk about a group.
 */
public record GroupName(UUID id, String name) {
}
