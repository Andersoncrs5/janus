package org.janus.modules.audit.adapter.in.web;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ResourceInfo;
import org.janus.modules.audit.domain.event.RequestRefused;
import org.janus.modules.audit.port.in.record.IRecordAuditUseCase;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.Refusal;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.CurrentProvenance;
import org.janus.shared.infrastructure.web.Problem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RefusalFilter")
class RefusalFilterTest {

    private static final Provenance PROVENANCE = new Provenance(
            Caller.builder().type(Caller.Type.SESSION).userId(UUID.randomUUID()).build(), null, null);

    @Mock
    ResourceInfo resource;

    @Mock
    CurrentProvenance currentProvenance;

    @Mock
    IRecordAuditUseCase recordAudit;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    ContainerRequestContext request;

    @Mock
    ContainerResponseContext response;

    @InjectMocks
    RefusalFilter filter;

    @RequiresPermission("doors:open")
    void open() {
    }

    @BeforeEach
    void setUp() throws Exception {
        lenient().when(resource.getResourceMethod()).thenReturn(getClass().getDeclaredMethod("open"));
        lenient().when(currentProvenance.get()).thenReturn(PROVENANCE);
        lenient().when(request.getMethod()).thenReturn("POST");
        lenient().when(request.getUriInfo().getPath()).thenReturn("/v1/door");
    }

    @ParameterizedTest
    @ValueSource(ints = {403, 429})
    @DisplayName("records what a known user did not get")
    void records(int status) {
        when(response.getStatus()).thenReturn(status);
        when(response.getEntity()).thenReturn(Problem.of(status, "No", "door_locked", List.of()));

        filter.filter(request, response);

        verify(recordAudit).execute(
                new RequestRefused("POST", "/v1/door", "doors:open", "door_locked"), PROVENANCE);
    }

    @ParameterizedTest
    @ValueSource(ints = {200, 400, 401, 404, 500})
    @DisplayName("leaves the other answers alone")
    void otherAnswers(int status) {
        when(response.getStatus()).thenReturn(status);

        filter.filter(request, response);

        verifyNoInteractions(recordAudit);
    }

    @Test
    @DisplayName("knows nobody behind a public endpoint, which records its own refusals")
    void anonymous() {
        when(response.getStatus()).thenReturn(429);
        when(currentProvenance.get()).thenReturn(new Provenance(null, null, null));

        filter.filter(request, response);

        verifyNoInteractions(recordAudit);
    }

    @Test
    @DisplayName("gives the answer also when the refusal cannot be recorded")
    void failure() {
        when(response.getStatus()).thenReturn(403);
        doThrow(new IllegalStateException("the database is gone")).when(recordAudit).execute(any(Refusal.class), any());

        assertThatCode(() -> filter.filter(request, response)).doesNotThrowAnyException();
    }
}
