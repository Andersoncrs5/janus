package org.janus.modules.authorization.port.in.group;

import org.janus.modules.authorization.application.dto.group.CreateGroupDTO;
import org.janus.modules.authorization.application.dto.group.GroupFilterDTO;
import org.janus.modules.authorization.application.dto.group.UpdateGroupDTO;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

public interface IManageGroupsUseCase {

    Page<GroupEntity> findAll(GroupFilterDTO filter);

    Result<GroupEntity> find(UUID id);

    Result<GroupEntity> create(CreateGroupDTO dto);

    Result<GroupEntity> update(UUID id, UpdateGroupDTO dto, Caller operator);

    /**
     * Nobody has a role because of the group from then on.
     */
    Result<Void> delete(UUID id, Caller operator);
}
