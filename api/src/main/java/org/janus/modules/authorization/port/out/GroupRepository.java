package org.janus.modules.authorization.port.out;

import org.janus.modules.authorization.application.dto.group.GroupFilterDTO;
import org.janus.modules.authorization.application.dto.group.GroupMemberFilterDTO;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.group.GroupMember;
import org.janus.modules.authorization.domain.group.GroupName;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface GroupRepository extends GenericRepository<GroupEntity, UUID> {

    Page<GroupEntity> findAll(GroupFilterDTO filter);

    Page<GroupMember> findMembers(UUID groupId, GroupMemberFilterDTO filter);

    boolean isMember(UUID groupId, UUID userId);

    /**
     * @return false when the user already is in it
     */
    boolean addMember(UUID groupId, UUID userId, @Nullable UUID operatorId);

    Set<UUID> findMemberIds(UUID groupId);

    /**
     * @return who was not in it before. Nobody adds a user who does not exist or was deleted
     */
    Set<UUID> addMembers(UUID groupId, Set<UUID> userIds, @Nullable UUID operatorId);

    /**
     * @return who was in it before
     */
    Set<UUID> removeMembers(UUID groupId, Set<UUID> userIds);

    /**
     * @return false when the user is not in it
     */
    boolean removeMember(UUID groupId, UUID userId);

    /**
     * @return the groups where the user was
     */
    List<UUID> removeFromAll(UUID userId);

    /**
     * @return false when the group already gives it
     */
    boolean addRole(UUID groupId, UUID roleId, @Nullable UUID operatorId);

    /**
     * @return false when the group does not give it
     */
    boolean removeRole(UUID groupId, UUID roleId);

    List<GroupName> findGroupsOf(UUID userId);

    /**
     * Goes through all users who are in a group, some at a time.
     *
     * @param last where the last part ended, {@code null} for the first one
     */
    List<UUID> findUsersInGroups(@Nullable UUID last, int limit);
}
