package org.janus.modules.scim.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.group.ProvisionGroupDTO;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.port.in.group.IProvisionGroupsUseCase;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.GroupAttributes;
import org.janus.modules.scim.domain.resource.ProvisionedGroup;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.resource.ScimProblem;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.modules.scim.port.out.ScimGroupRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
class GroupKeeper implements ResourceKeeper {

    private final ScimGroupRepository repository;
    private final IProvisionGroupsUseCase groups;
    private final Validator validator;

    @Override
    public ResourceType type() {
        return ResourceType.GROUP;
    }

    @Override
    public Optional<Found<Resource>> findAll(ResourceSearch search, boolean withValues) {
        return repository.findAll(search, withValues).map(found -> found.map(GroupKeeper::toResource));
    }

    @Override
    public Optional<Resource> find(UUID id, boolean withValues) {
        return repository.findById(id, withValues).map(GroupKeeper::toResource);
    }

    @Override
    public Optional<Resource> findForUpdate(UUID id) {
        return repository.findByIdForUpdate(id).map(GroupKeeper::toResource);
    }

    private static Resource toResource(ProvisionedGroup group) {
        return new Resource(ResourceType.GROUP, group.id(), group.version(), group.createdAt(), group.updatedAt(),
                GroupAttributes.of(group));
    }

    @Override
    public Result<UUID> create(Map<String, Object> attributes, Caller operator) {
        return read(attributes)
                .flatMap(dto -> Refusals.translate(groups.create(dto, operator)))
                .map(GroupEntity::getId);
    }

    @Override
    public Result<Void> change(Resource before, Map<String, Object> attributes, Caller operator) {
        return read(attributes)
                .flatMap(dto -> Refusals.translate(groups.replace(before.id(), dto, operator)))
                .flatMap(done -> Result.ok());
    }

    private Result<ProvisionGroupDTO> read(Map<String, Object> attributes) {
        return GroupAttributes.membersIn(attributes)
                .map(members -> new ProvisionGroupDTO(
                        (String) attributes.get("displayName"), (String) attributes.get("externalId"), members))
                .flatMap(dto -> dto.name() == null
                        ? ScimProblem.INVALID_VALUE.because("A group needs a displayName")
                        : Refusals.check(validator, dto));
    }

    @Override
    public Result<Void> delete(Resource before, Caller operator) {
        return groups.delete(before.id());
    }
}
