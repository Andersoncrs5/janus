package org.janus.modules.authorization.port.in.group;

import org.janus.modules.authorization.application.dto.group.ProvisionGroupDTO;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * For another system that decides who is in its groups. It sees no other group. Which roles a group has is not its
 * business: whoever gave them to the group could give them to everybody.
 */
public interface IProvisionGroupsUseCase {

    Result<GroupEntity> create(ProvisionGroupDTO dto, Caller operator);

    /**
     * Makes the group what the other system says, and tells only what is different.
     */
    Result<GroupEntity> replace(UUID id, ProvisionGroupDTO dto, Caller operator);

    Result<Void> delete(UUID id);
}
