package org.janus.shared.infrastructure.web;

import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.janus.shared.domain.filter.FilterParameters;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Refuses the parameters that a list does not have. A filter with a wrong name would leave everything in the list, and
 * whoever wrote it would believe that it is narrow.
 */
public class UnknownParameters {

    /**
     * OAuth wants its own endpoints to ignore what they do not know.
     */
    private static final String OWN_API = "/v1/";

    private final Map<Method, Set<String>> known = new ConcurrentHashMap<>();

    @ServerRequestFilter
    public @Nullable Response refuse(ResourceInfo endpoint, UriInfo uri) {
        Set<String> given = uri.getQueryParameters().keySet();
        if (given.isEmpty() || !isOurs(endpoint.getResourceClass())) {
            return null;
        }
        Set<String> names = known.computeIfAbsent(endpoint.getResourceMethod(), UnknownParameters::parametersOf);
        List<FieldError> errors = given.stream()
                .filter(name -> !names.contains(name))
                .sorted()
                .map(name -> new FieldError(name, "is not one of " + String.join(", ", names)))
                .toList();
        return names.isEmpty() || errors.isEmpty()
                ? null
                : Responses.problem(Result.invalid("The query has parameters that do not exist", errors));
    }

    private static boolean isOurs(Class<?> controller) {
        Path path = controller.getAnnotation(Path.class);
        return path != null && path.value().startsWith(OWN_API);
    }

    private static Set<String> parametersOf(Method endpoint) {
        Set<String> names = new TreeSet<>();
        for (Parameter parameter : endpoint.getParameters()) {
            if (parameter.isAnnotationPresent(QueryParam.class)) {
                names.add(parameter.getAnnotation(QueryParam.class).value());
            } else if (parameter.isAnnotationPresent(BeanParam.class)) {
                names.addAll(FilterParameters.of(parameter.getType()).names());
            }
        }
        return names;
    }
}
