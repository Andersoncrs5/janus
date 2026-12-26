package org.janus.modules.authorization.port.in.group;

import org.janus.modules.authorization.application.dto.group.GroupMemberFilterDTO;
import org.janus.modules.authorization.domain.group.GroupMember;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * Decides who is in the groups that no other system takes care of. To add somebody gives them the roles of the group, so
 * it needs the same as to give them the roles one by one.
 */
public interface IManageGroupMembersUseCase {

    Result<Page<GroupMember>> findAll(UUID groupId, GroupMemberFilterDTO filter);

    /**
     * It is fine when the user already is in it.
     */
    Result<Void> add(UUID groupId, UUID userId, Caller operator);

    Result<Void> remove(UUID groupId, UUID userId, Caller operator);

    /**
     * For a user who is gone.
     */
    void removeFromAll(UUID userId);
}
