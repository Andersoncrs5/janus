package org.janus.modules.authorization.application.service.group;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.group.GroupDTO;
import org.janus.modules.authorization.application.dto.group.ProvisionGroupDTO;
import org.janus.modules.authorization.application.mapper.GroupMapper;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.event.GroupChanged;
import org.janus.modules.authorization.domain.event.GroupMemberChanged;
import org.janus.modules.authorization.port.in.group.IProvisionGroupsUseCase;
import org.janus.modules.authorization.port.out.GroupRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class ProvisionGroupsUseCase implements IProvisionGroupsUseCase {

    private final GroupRepository repository;
    private final GroupMapper mapper;
    private final ChangeFinder changes;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<GroupEntity> create(ProvisionGroupDTO dto, Caller operator) {
        GroupEntity group = GroupEntity.builder().isProvisioned(true).build();
        describe(group, dto);
        return guard(() -> Result.created(repository.insert(group)), GroupConstraints.ERRORS)
                .onSuccess(stored -> events.fire(new GroupChanged(stored.getId(), Change.CREATED)))
                .flatMap(stored -> add(stored.getId(), dto.members(), operator).flatMap(_ -> Result.created(stored)));
    }

    @Override
    @ResultTransaction
    public Result<GroupEntity> replace(UUID id, ProvisionGroupDTO dto, Caller operator) {
        GroupEntity group = findProvisionedForUpdate(id);
        if (group == null) {
            return GroupConstraints.unknown();
        }
        GroupDTO before = mapper.toDTO(group);
        describe(group, dto);
        List<FieldChange> differences = changes.between(before, mapper.toDTO(group));
        Set<UUID> members = repository.findMemberIds(id);
        Set<UUID> gone = without(members, dto.members());
        Set<UUID> added = without(dto.members(), members);
        if (differences.isEmpty() && gone.isEmpty() && added.isEmpty()) {
            return Result.ok(group);
        }
        // With other members it is another version of the group
        return guard(() -> Result.ok(repository.save(group)), GroupConstraints.ERRORS)
                .flatMap(saved -> add(id, added, operator))
                .flatMap(_ -> {
                    remove(id, gone);
                    if (!differences.isEmpty()) {
                        events.fire(new GroupChanged(id, Change.UPDATED, differences));
                    }
                    return Result.ok(group);
                });
    }

    private static void describe(GroupEntity group, ProvisionGroupDTO dto) {
        group.setName(dto.name().strip());
        group.setExternalId(dto.externalId());
    }

    private static Set<UUID> without(Set<UUID> all, Set<UUID> others) {
        Set<UUID> rest = new HashSet<>(all);
        rest.removeAll(others);
        return rest;
    }

    private Result<Void> add(UUID id, Set<UUID> users, Caller operator) {
        if (operator.userId() != null && users.contains(operator.userId())) {
            return Result.forbidden("A system cannot add the account whose key it uses to a group");
        }
        Set<UUID> added = repository.addMembers(id, users, operator.userId());
        Set<UUID> unknown = without(users, added);
        if (!unknown.isEmpty()) {
            return Result.badRequest("There is no user " + unknown.iterator().next());
        }
        tell(id, added, Change.CREATED);
        return Result.ok();
    }

    private void remove(UUID id, Set<UUID> users) {
        tell(id, repository.removeMembers(id, users), Change.DELETED);
    }

    private void tell(UUID id, Set<UUID> users, Change change) {
        users.forEach(userId -> events.fire(new GroupMemberChanged(userId, id, change)));
    }

    @Override
    @ResultTransaction
    public Result<Void> delete(UUID id) {
        if (findProvisionedForUpdate(id) == null) {
            return GroupConstraints.unknown();
        }
        repository.deleteById(id);
        events.fire(new GroupChanged(id, Change.DELETED));
        return Result.ok();
    }

    private @Nullable GroupEntity findProvisionedForUpdate(UUID id) {
        return repository.findByIdForUpdate(id).filter(GroupEntity::getIsProvisioned).orElse(null);
    }
}
