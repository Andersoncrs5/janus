package org.janus.modules.scim.application.service;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.scim.application.dto.ResourceSearchDTO;
import org.janus.modules.scim.domain.patch.PatchOperation;
import org.janus.modules.scim.domain.patch.ResourcePatch;
import org.janus.modules.scim.domain.resource.EntityTag;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.resource.ResourceReader;
import org.janus.modules.scim.domain.resource.ScimProblem;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.modules.scim.port.in.IManageResourcesUseCase;
import org.janus.modules.scim.port.out.ScimUserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toUnmodifiableMap;

@ApplicationScoped
public class ManageResourcesUseCase implements IManageResourcesUseCase {

    private final Map<ResourceType, ResourceKeeper> keepers;
    private final ScimUserRepository users;

    public ManageResourcesUseCase(UserKeeper users, GroupKeeper groups, ScimUserRepository repository) {
        this.keepers = Stream.of(users, groups).collect(toUnmodifiableMap(ResourceKeeper::type, identity()));
        this.users = repository;
    }

    @Override
    public Result<Found<Resource>> findAll(ResourceType type, ResourceSearchDTO search, boolean withValues) {
        return search.toSearch(type.getSchema())
                .flatMap(wanted -> keepers.get(type).findAll(wanted, withValues)
                        .map(Result::ok)
                        .orElseGet(() -> ScimProblem.INVALID_FILTER.because(
                                "Janus cannot search or sort by one of these attributes")));
    }

    @Override
    public Result<Resource> find(ResourceType type, UUID id, boolean withValues) {
        return keepers.get(type).find(id, withValues).map(Result::ok).orElseGet(() -> unknown(type, id));
    }

    private static <T> Result<T> unknown(ResourceType type, UUID id) {
        return Result.notFound("There is no %s with the id %s".formatted(type.getName(), id));
    }

    @Override
    @ResultTransaction
    public Result<Resource> create(ResourceType type, Map<String, Object> given, Caller operator) {
        return ResourceReader.read(given, type.getSchema())
                .flatMap(attributes -> keepers.get(type).create(attributes, operator))
                .flatMap(id -> find(type, id, true))
                .flatMap(Result::created);
    }

    @Override
    @ResultTransaction
    public Result<Resource> replace(
            ResourceType type, UUID id, @Nullable String version, Map<String, Object> given, Caller operator) {
        return change(type, id, version, operator, before -> ResourceReader.read(given, type.getSchema()));
    }

    @Override
    @ResultTransaction
    public Result<Resource> patch(ResourceType type, UUID id, @Nullable String version,
                                  List<PatchOperation> operations, Caller operator) {
        return change(type, id, version, operator,
                before -> ResourcePatch.apply(before.attributes(), operations, type.getSchema()));
    }

    private Result<Resource> change(ResourceType type, UUID id, @Nullable String version, Caller operator,
                                    Function<Resource, Result<Map<String, Object>>> changes) {
        ResourceKeeper keeper = keepers.get(type);
        return lock(keeper, id, version)
                .flatMap(before -> changes.apply(before)
                        .flatMap(attributes -> keeper.change(before, attributes, operator)))
                .flatMap(done -> find(type, id, true));
    }

    @Override
    @ResultTransaction
    public Result<Void> delete(ResourceType type, UUID id, @Nullable String version, Caller operator) {
        ResourceKeeper keeper = keepers.get(type);
        return lock(keeper, id, version).flatMap(before -> keeper.delete(before, operator));
    }

    private static Result<Resource> lock(ResourceKeeper keeper, UUID id, @Nullable String version) {
        Resource resource = keeper.findForUpdate(id).orElse(null);
        if (resource == null) {
            return unknown(keeper.type(), id);
        }
        return EntityTag.matches(version, resource.version())
                ? Result.ok(resource)
                : Result.failure("Somebody else changed it. Its version is " + EntityTag.of(resource.version()), 412);
    }

    @Override
    @ResultTransaction
    public void forget(UUID userId) {
        users.forget(userId);
    }
}
