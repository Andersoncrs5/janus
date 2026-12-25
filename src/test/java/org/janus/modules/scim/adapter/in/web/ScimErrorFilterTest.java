package org.janus.modules.scim.adapter.in.web;

import jakarta.annotation.Nullable;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.UriInfo;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.infrastructure.web.Problem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ScimErrorFilter")
class ScimErrorFilterTest {

    private final ScimErrorFilter filter = new ScimErrorFilter();

    @Mock
    ContainerRequestContext request;

    @Mock
    ContainerResponseContext response;

    @Mock
    UriInfo uri;

    @Captor
    ArgumentCaptor<ScimError> error;

    static Stream<Arguments> problems() {
        List<FieldError> errors = List.of(new FieldError("sortOrder", "must be ascending"));
        return Stream.of(
                argumentSet("what is not JSON", Problem.of(400, "Not JSON"), "400", "invalidSyntax", "Not JSON"),
                argumentSet("a wrong parameter", Problem.of(400, "Wrong", null, errors), "400", "invalidValue",
                        "Wrong: sortOrder must be ascending"),
                argumentSet("what SCIM itself refuses", Problem.of(400, "Not a filter", "invalidFilter", List.of()),
                        "400", "invalidFilter", "Not a filter"),
                argumentSet("a taken name", Problem.of(409, "Taken", "uniqueness", List.of()), "409", "uniqueness",
                        "Taken"),
                argumentSet("who may not do it", Problem.of(403, "No"), "403", null, "No"),
                argumentSet("a missing resource", Problem.of(404, "Nothing"), "404", null, "Nothing"));
    }

    @ParameterizedTest
    @MethodSource("problems")
    @DisplayName("says in the words of the protocol what went wrong with ")
    void translates(Problem problem, String status, @Nullable String type, String detail) {
        when(response.getEntity()).thenReturn(problem);
        when(request.getUriInfo()).thenReturn(uri);
        when(uri.getPath()).thenReturn("/scim/v2/Users");

        filter.filter(request, response);

        verify(response).setEntity(error.capture(), any(), eq(MediaType.valueOf("application/scim+json")));
        assertThat(error.getValue()).isEqualTo(new ScimError(
                List.of("urn:ietf:params:scim:api:messages:2.0:Error"), status, type, detail));
    }

    @Test
    @DisplayName("leaves the rest of the API and the other answers alone")
    void others() {
        when(response.getEntity()).thenReturn(Map.of(), Problem.of(404, "Nothing"));
        when(request.getUriInfo()).thenReturn(uri);
        when(uri.getPath()).thenReturn("/v1/user");

        filter.filter(request, response);
        filter.filter(request, response);

        verify(response, never()).setEntity(any(), any(), any());
    }
}
