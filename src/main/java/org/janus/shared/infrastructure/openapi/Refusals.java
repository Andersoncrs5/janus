package org.janus.shared.infrastructure.openapi;

import org.eclipse.microprofile.openapi.OASFactory;
import org.eclipse.microprofile.openapi.models.Operation;
import org.eclipse.microprofile.openapi.models.media.Content;
import org.eclipse.microprofile.openapi.models.parameters.Parameter;
import org.eclipse.microprofile.openapi.models.responses.APIResponse;
import org.janus.shared.infrastructure.web.Problem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * How an endpoint answers when it does not do what was asked. The endpoint says the reasons that are only its own, and
 * here come the ones that many have.
 */
record Refusals(String path, Operation operation, Entrance entrance) {

    private static final String PROBLEM = "Problem";

    /**
     * The ones that need no other words, by status.
     */
    private static final Map<String, String> SHARED = Map.of(
            "429", "TooManyRequests",
            "500", "InternalServerError",
            "503", "ServiceUnavailable");

    void describe() {
        boolean hasBody = operation.getRequestBody() != null;
        boolean hasQuery = operation.getParameters() != null && operation.getParameters().stream()
                .anyMatch(parameter -> parameter.getIn() == Parameter.In.QUERY);
        if (hasBody || hasQuery) {
            add("400", List.of("The input is not valid: `errors` says what is wrong with each field"));
        } else if (entrance.isOnce()) {
            add("400", List.of("The header `Idempotency-Key` is missing or is not a UUID"));
        }
        add("401", entrance.unauthorized());
        add("403", entrance.forbidden());
        if (path.contains("{") && response("404") == null) {
            add("404", List.of("The path has an id that is not one"));
        }
        if (entrance.isOnce()) {
            add("409", List.of("The first request with this `Idempotency-Key` still runs (`idempotency_key_in_use`)"));
            share("422", "IdempotencyKeyReused");
        }
        if (hasBody) {
            share("415", "UnsupportedMediaType");
        }
        SHARED.forEach(this::share);
        operation.getResponses().getAPIResponses().forEach((status, response) -> {
            if (status.compareTo("400") >= 0 && response.getRef() == null && response.getContent() == null) {
                response.setContent(problem());
            }
        });
    }

    /**
     * The reasons that the endpoint gives come after the ones of everybody.
     */
    private void add(String status, List<String> reasons) {
        if (reasons.isEmpty()) {
            return;
        }
        APIResponse response = response(status);
        List<String> all = new ArrayList<>(reasons);
        if (response == null) {
            response = OASFactory.createAPIResponse();
            operation.getResponses().addAPIResponse(status, response);
        } else {
            all.addAll(response.getDescription().lines().toList());
        }
        response.setDescription(all.size() == 1
                ? all.getFirst()
                : all.stream().map("- "::concat).collect(Collectors.joining("\n")));
        if ("401".equals(status)) {
            response.addHeader("WWW-Authenticate", OASFactory.createHeader().ref("WwwAuthenticate"));
        }
    }

    private void share(String status, String name) {
        if (response(status) == null) {
            operation.getResponses().addAPIResponse(status, OASFactory.createAPIResponse().ref(name));
        }
    }

    private APIResponse response(String status) {
        return operation.getResponses().getAPIResponse(status);
    }

    private static Content problem() {
        return OASFactory.createContent().addMediaType(Problem.MEDIA_TYPE,
                OASFactory.createMediaType().schema(OASFactory.createSchema().ref(PROBLEM)));
    }
}
