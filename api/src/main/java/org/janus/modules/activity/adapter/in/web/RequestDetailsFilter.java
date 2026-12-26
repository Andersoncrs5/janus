package org.janus.modules.activity.adapter.in.web;

import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import jakarta.annotation.Nullable;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.container.ResourceInfo;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.infrastructure.web.CurrentProvenance;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

import java.lang.reflect.AnnotatedElement;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Tells the {@link RequestRecorder} which endpoint answered, and for whom.
 */
@RequiredArgsConstructor
public class RequestDetailsFilter {

    private final CurrentVertxRequest currentRequest;
    private final CurrentProvenance currentProvenance;

    @ServerResponseFilter
    public void keep(ResourceInfo endpoint) {
        new RequestDetails(routeOf(endpoint), Actor.of(currentProvenance.get())).keepIn(currentRequest.getCurrent());
    }

    @Nullable
    private static String routeOf(ResourceInfo endpoint) {
        if (endpoint.getResourceMethod() == null) {
            return null;
        }
        return Stream.<AnnotatedElement>of(endpoint.getResourceClass(), endpoint.getResourceMethod())
                .map(element -> element.getAnnotation(Path.class))
                .filter(Objects::nonNull)
                .flatMap(path -> Stream.of(path.value().split("/")))
                .filter(part -> !part.isEmpty())
                .collect(Collectors.joining("/", "/", ""));
    }
}
