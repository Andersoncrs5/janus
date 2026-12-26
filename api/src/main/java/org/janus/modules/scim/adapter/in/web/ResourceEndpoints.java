package org.janus.modules.scim.adapter.in.web;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.scim.application.dto.ResourceSearchDTO;
import org.janus.modules.scim.application.dto.ShownDTO;
import org.janus.modules.scim.domain.resource.EntityTag;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.Projection;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.modules.scim.port.in.IManageResourcesUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.web.Responses;

import java.util.Map;
import java.util.UUID;

/**
 * What the endpoints of all kinds of resources have in common, which is everything but the kind.
 */
@ApplicationScoped
@RequiredArgsConstructor
class ResourceEndpoints {

    /**
     * What a resource may have many of, and needs another look into the database.
     */
    private static final Map<ResourceType, String> VALUES =
            Map.of(ResourceType.USER, "groups", ResourceType.GROUP, "members");

    private final IManageResourcesUseCase resources;
    private final ResourceRenderer renderer;
    private final CurrentUser currentUser;

    Response findAll(ResourceType type, ResourceSearchDTO search, ShownDTO shown) {
        Projection projection = shown.toProjection(type.getSchema());
        Result<Found<Resource>> found = resources.findAll(type, search, hasValues(type, projection));
        if (found.isFailure()) {
            return Responses.problem(found);
        }
        Found<Map<String, Object>> page = found.getData().map(resource -> renderer.render(resource, projection));
        return Response.ok(Scim.list(page.total(), page.startIndex(), page.items())).build();
    }

    private static boolean hasValues(ResourceType type, Projection projection) {
        return projection.includes(VALUES.get(type));
    }

    Response find(ResourceType type, UUID id, ShownDTO shown) {
        Projection projection = shown.toProjection(type.getSchema());
        return answer(resources.find(type, id, hasValues(type, projection)), projection);
    }

    Response create(ResourceType type, Map<String, Object> body, ShownDTO shown) {
        return answer(resources.create(type, body, currentUser.caller()), shown.toProjection(type.getSchema()));
    }

    Response replace(ResourceType type, UUID id, @Nullable String version, Map<String, Object> body, ShownDTO shown) {
        return answer(resources.replace(type, id, version, body, currentUser.caller()),
                shown.toProjection(type.getSchema()));
    }

    /**
     * Who changes a group, one member after the other, does not want to read all of them each time.
     */
    Response patch(ResourceType type, UUID id, @Nullable String version, Map<String, Object> body, ShownDTO shown) {
        Result<Resource> changed = PatchReader.read(body)
                .flatMap(operations -> resources.patch(type, id, version, operations, currentUser.caller()));
        return changed.isSuccess() && type == ResourceType.GROUP && !shown.isChosen()
                ? describe(Response.noContent(), changed.getData())
                : answer(changed, shown.toProjection(type.getSchema()));
    }

    Response delete(ResourceType type, UUID id, @Nullable String version) {
        Result<Void> deleted = resources.delete(type, id, version, currentUser.caller());
        return deleted.isFailure() ? Responses.problem(deleted) : Response.noContent().build();
    }

    private Response answer(Result<Resource> result, Projection projection) {
        if (result.isFailure()) {
            return Responses.problem(result);
        }
        Resource resource = result.getData();
        return describe(
                Response.status(result.getStatus()).entity(renderer.render(resource, projection)), resource);
    }

    private Response describe(Response.ResponseBuilder response, Resource resource) {
        return response
                .header(HttpHeaders.LOCATION, renderer.locationOf(resource))
                .header(HttpHeaders.ETAG, EntityTag.of(resource.version()))
                .build();
    }
}
