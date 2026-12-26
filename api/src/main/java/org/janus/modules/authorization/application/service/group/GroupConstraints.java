package org.janus.modules.authorization.application.service.group;

import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.shared.domain.result.Result;

import java.util.Map;

/**
 * What to answer when a rule of the groups table is broken.
 */
final class GroupConstraints {

    static final Map<String, Result<GroupEntity>> ERRORS = Map.of(
            "uk_groups_name_active", Result.conflict("Group already exists with this name"),
            "uk_groups_external_id_active", Result.conflict("Group already exists with this external id"));

    private GroupConstraints() {
    }

    static <T> Result<T> unknown() {
        return Result.notFound("Group not found");
    }
}
