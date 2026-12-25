package org.janus.modules.authorization.application.service.group;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.group.GroupMemberFilterDTO;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.event.GroupMemberChanged;
import org.janus.modules.authorization.domain.group.GroupMember;
import org.janus.modules.authorization.port.in.group.IManageGroupMembersUseCase;
import org.janus.modules.authorization.port.out.GroupRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageGroupMembersUseCase implements IManageGroupMembersUseCase {

    private final GroupRepository repository;
    private final RoleRepository roles;
    private final PrivilegeGuard privilegeGuard;
    private final Event<DomainEvent> events;

    @Override
    public Result<Page<GroupMember>> findAll(UUID groupId, GroupMemberFilterDTO filter) {
        return repository.existsById(groupId)
                ? Result.ok(repository.findMembers(groupId, filter))
                : GroupConstraints.unknown();
    }

    @Override
    @ResultTransaction
    public Result<Void> add(UUID groupId, UUID userId, Caller operator) {
        if (userId.equals(operator.userId())) {
            return Result.forbidden("Cannot add yourself to a group");
        }
        return findOwn(groupId).flatMap(group ->
                privilegeGuard.checkAssignments(roles.findByGroupId(groupId), operator)
                        .flatMap(allowed -> guard(
                                () -> Result.ok(repository.addMember(groupId, userId, operator.userId())),
                                Map.of("fk_group_members_user", Result.notFound("User not found"))))
                        .flatMap(added -> added ? finish(group, userId, Change.CREATED) : Result.ok()));
    }

    @Override
    @ResultTransaction
    public Result<Void> remove(UUID groupId, UUID userId, Caller operator) {
        return findOwn(groupId).flatMap(group ->
                privilegeGuard.checkRevocations(roles.findByGroupId(groupId), operator)
                        .flatMap(allowed -> repository.removeMember(groupId, userId)
                                ? finish(group, userId, Change.DELETED)
                                : Result.notFound("The user is not in this group")));
    }

    /**
     * Two parties that decide who is in a group would undo what the other one did.
     */
    private Result<GroupEntity> findOwn(UUID groupId) {
        GroupEntity group = repository.findByIdForUpdate(groupId).orElse(null);
        if (group == null) {
            return GroupConstraints.unknown();
        }
        return group.getIsProvisioned()
                ? Result.<GroupEntity>conflict("Another system decides who is in this group").withCode("provisioned_group")
                : Result.ok(group);
    }

    /**
     * With other members it is another version of the group.
     */
    private Result<Void> finish(GroupEntity group, UUID userId, Change change) {
        repository.save(group);
        events.fire(new GroupMemberChanged(userId, group.getId(), change));
        return Result.ok();
    }

    @Override
    @ResultTransaction
    public void removeFromAll(UUID userId) {
        repository.removeFromAll(userId)
                .forEach(groupId -> events.fire(new GroupMemberChanged(userId, groupId, Change.DELETED)));
    }
}
