package org.janus.shared.infrastructure.openapi;

import io.quarkus.smallrye.openapi.OpenApiFilter;
import org.eclipse.microprofile.openapi.OASFilter;
import org.eclipse.microprofile.openapi.models.OpenAPI;
import org.eclipse.microprofile.openapi.models.Operation;
import org.eclipse.microprofile.openapi.models.PathItem;
import org.eclipse.microprofile.openapi.models.media.Content;
import org.eclipse.microprofile.openapi.models.responses.APIResponse;
import org.jboss.jandex.AnnotationInstance;
import org.jboss.jandex.AnnotationTarget;
import org.jboss.jandex.IndexView;
import org.jboss.jandex.MethodInfo;

import java.util.HashMap;
import java.util.Map;

/**
 * Finishes the description of the API with what the endpoints already say in their annotations: who may get in, and how
 * they refuse. It runs when the application is built.
 */
@OpenApiFilter(OpenApiFilter.RunStage.BUILD)
public class ApiDescription implements OASFilter {

    private static final String CONTROLLER = "Controller";

    /**
     * What a person sees in the browser is not for programs.
     */
    private static final String PAGE = "PageController_";

    private final Map<String, MethodInfo> endpoints = new HashMap<>();

    public ApiDescription(IndexView index) {
        for (AnnotationInstance path : index.getAnnotations("jakarta.ws.rs.Path")) {
            if (path.target().kind() == AnnotationTarget.Kind.CLASS) {
                for (MethodInfo method : path.target().asClass().methods()) {
                    endpoints.put(path.target().asClass().simpleName() + "_" + method.name(), method);
                }
            }
        }
    }

    @Override
    public void filterOpenAPI(OpenAPI document) {
        FieldMeanings meanings = FieldMeanings.read();
        Successes successes = new Successes(document.getComponents());
        for (Map.Entry<String, PathItem> path : Map.copyOf(document.getPaths().getPathItems()).entrySet()) {
            PathItem item = path.getValue();
            Map.copyOf(item.getOperations()).forEach((method, operation) -> {
                if (operation.getOperationId().contains(PAGE)) {
                    item.setOperation(method, null);
                } else {
                    describe(path.getKey(), operation, successes);
                    meanings.explain(operation);
                }
            });
            if (item.getOperations().isEmpty()) {
                document.getPaths().removePathItem(path.getKey());
            }
        }
        meanings.explain(document.getComponents());
    }

    private void describe(String path, Operation operation, Successes successes) {
        MethodInfo endpoint = endpoints.get(operation.getOperationId());
        if (endpoint != null) {
            successes.describe(operation, endpoint);
        }
        Entrance entrance = endpoint == null ? Entrance.OPEN : Entrance.of(endpoint, operation);
        entrance.describe(operation);
        new Refusals(path, operation, entrance).describe();
        operation.getResponses().getAPIResponses().values().forEach(ApiDescription::withoutEmptyBody);
        operation.setOperationId(operation.getOperationId().replace(CONTROLLER, ""));
    }

    /**
     * An empty {@code @Content} is how an endpoint says that there is no body.
     */
    private static void withoutEmptyBody(APIResponse response) {
        Content content = response.getContent();
        if (content != null && content.getMediaTypes().values().stream().allMatch(type -> type.getSchema() == null)) {
            response.setContent(null);
        }
    }
}
