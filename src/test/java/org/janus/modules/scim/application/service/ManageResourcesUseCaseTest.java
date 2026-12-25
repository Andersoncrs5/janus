package org.janus.modules.scim.application.service;

import org.janus.modules.scim.application.dto.ResourceSearchDTO;
import org.janus.modules.scim.domain.filter.Filter;
import org.janus.modules.scim.domain.patch.PatchAction;
import org.janus.modules.scim.domain.patch.PatchOperation;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.modules.scim.port.out.ScimUserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageResourcesUseCase")
class ManageResourcesUseCaseTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T10:00:00Z");
    private static final Resource ANA = new Resource(ResourceType.USER, ID, 7, NOW, NOW,
            Map.of("userName", "ana", "displayName", "Ana"));

    @Mock
    UserKeeper users;

    @Mock
    GroupKeeper groups;

    @Mock
    ScimUserRepository repository;

    @Captor
    ArgumentCaptor<Map<String, Object>> attributes;

    @Captor
    ArgumentCaptor<ResourceSearch> search;

    private ManageResourcesUseCase useCase;

    @BeforeEach
    void setUp() {
        when(users.type()).thenReturn(ResourceType.USER);
        when(groups.type()).thenReturn(ResourceType.GROUP);
        useCase = new ManageResourcesUseCase(users, groups, repository);
    }

    @Nested
    @DisplayName("looks for resources")
    class Search {

        @Test
        @DisplayName("of the kind that somebody wants")
        void finds() {
            Found<Resource> found = new Found<>(1, 1, List.of(ANA));
            when(users.findAll(any(), eq(true))).thenReturn(Optional.of(found));

            Result<Found<Resource>> result = useCase.findAll(ResourceType.USER,
                    ResourceSearchDTO.builder().filter("userName eq \"ana\"").count(5).build(), true);

            assertThat(result.getData()).isSameAs(found);
            verify(users).findAll(search.capture(), eq(true));
            assertThat(search.getValue()).returns(5, ResourceSearch::count).returns(1L, ResourceSearch::startIndex)
                    .extracting(ResourceSearch::filter).isInstanceOf(Filter.Comparison.class);
            verify(groups, never()).findAll(any(), anyBoolean());
        }

        @Test
        @DisplayName("and says when the question makes no sense, or nobody can answer it")
        void refuses() {
            assertThat(useCase.findAll(ResourceType.USER, ResourceSearchDTO.builder().filter("(").build(), true))
                    .returns(400, Result::getStatus).returns("invalidFilter", Result::getCode);
            verify(users, never()).findAll(any(), anyBoolean());

            when(users.findAll(any(), anyBoolean())).thenReturn(Optional.empty());
            assertThat(useCase.findAll(ResourceType.USER, new ResourceSearchDTO(), true))
                    .returns(400, Result::getStatus).returns("invalidFilter", Result::getCode);
        }

        @Test
        @DisplayName("and finds one of them, or nothing")
        void findsOne() {
            when(groups.find(ID, false)).thenReturn(Optional.empty());
            when(users.find(ID, false)).thenReturn(Optional.of(ANA));

            assertThat(useCase.find(ResourceType.USER, ID, false).getData()).isSameAs(ANA);
            assertThat(useCase.find(ResourceType.GROUP, ID, false)).returns(404, Result::getStatus)
                    .extracting(Result::getError).asString().contains("Group", ID.toString());
        }
    }

    @Nested
    @DisplayName("creates a resource")
    class Creation {

        @Test
        @DisplayName("with what the schema knows, and gives it back as it is now")
        void creates() {
            when(users.create(any(), eq(OPERATOR))).thenReturn(Result.ok(ID));
            when(users.find(ID, true)).thenReturn(Optional.of(ANA));

            Result<Resource> result = useCase.create(ResourceType.USER,
                    Map.of("USERNAME", "ana", "shoeSize", 42, "id", "mine"), OPERATOR);

            assertThat(result).returns(201, Result::getStatus).returns(ANA, Result::getData);
            verify(users).create(attributes.capture(), eq(OPERATOR));
            assertThat(attributes.getValue()).containsExactlyEntriesOf(Map.of("userName", "ana"));
        }

        @Test
        @DisplayName("but not when a value is of another type, nor when the keeper refuses")
        void refuses() {
            assertThat(useCase.create(ResourceType.USER, Map.of("active", "maybe"), OPERATOR))
                    .returns("invalidValue", Result::getCode);
            verify(users, never()).create(any(), any());

            when(users.create(any(), any())).thenReturn(Result.conflict("Taken"));
            assertThat(useCase.create(ResourceType.USER, Map.of(), OPERATOR)).returns(409, Result::getStatus);
            verify(users, never()).find(any(), anyBoolean());
        }
    }

    @Nested
    @DisplayName("changes a resource")
    class Changes {

        @Test
        @DisplayName("after it locked it, to what the other system says")
        void replaces() {
            when(users.findForUpdate(ID)).thenReturn(Optional.of(ANA));
            when(users.change(any(), any(), any())).thenReturn(Result.ok());
            when(users.find(ID, true)).thenReturn(Optional.of(ANA));

            Result<Resource> result = useCase.replace(
                    ResourceType.USER, ID, "W/\"7\"", Map.of("userName", "bia"), OPERATOR);

            assertThat(result).returns(200, Result::getStatus).returns(ANA, Result::getData);
            InOrder order = inOrder(users);
            order.verify(users).findForUpdate(ID);
            order.verify(users).change(ANA, Map.of("userName", "bia"), OPERATOR);
            order.verify(users).find(ID, true);
        }

        @Test
        @DisplayName("in some parts, and keeps the others")
        void patches() {
            when(users.findForUpdate(ID)).thenReturn(Optional.of(ANA));
            when(users.change(any(), any(), any())).thenReturn(Result.ok());
            when(users.find(ID, true)).thenReturn(Optional.of(ANA));

            useCase.patch(ResourceType.USER, ID, null,
                    List.of(new PatchOperation(PatchAction.REPLACE, "displayName", "Bia")), OPERATOR);

            verify(users).change(eq(ANA), attributes.capture(), eq(OPERATOR));
            assertThat(attributes.getValue()).isEqualTo(Map.of("userName", "ana", "displayName", "Bia"));
        }

        @Test
        @DisplayName("but not a version that somebody else changed")
        void lostUpdate() {
            when(users.findForUpdate(ID)).thenReturn(Optional.of(ANA));

            assertThat(useCase.replace(ResourceType.USER, ID, "W/\"6\"", Map.of(), OPERATOR))
                    .returns(412, Result::getStatus).extracting(Result::getError).asString().contains("W/\"7\"");
            assertThat(useCase.patch(ResourceType.USER, ID, "\"6\"", List.of(), OPERATOR))
                    .returns(412, Result::getStatus);
            assertThat(useCase.delete(ResourceType.USER, ID, "\"6\"", OPERATOR)).returns(412, Result::getStatus);
            verify(users, never()).change(any(), any(), any());
            verify(users, never()).delete(any(), any());
        }

        @Test
        @DisplayName("but not one that is not there")
        void unknown() {
            when(users.findForUpdate(ID)).thenReturn(Optional.empty());

            assertThat(useCase.replace(ResourceType.USER, ID, null, Map.of(), OPERATOR))
                    .returns(404, Result::getStatus);
            assertThat(useCase.delete(ResourceType.USER, ID, null, OPERATOR)).returns(404, Result::getStatus);
        }

        @Test
        @DisplayName("and says why the keeper refuses it")
        void refused() {
            when(users.findForUpdate(ID)).thenReturn(Optional.of(ANA));
            when(users.change(any(), any(), any())).thenReturn(Result.forbidden("Not this one"));

            assertThat(useCase.replace(ResourceType.USER, ID, null, Map.of(), OPERATOR))
                    .returns(403, Result::getStatus).returns("Not this one", Result::getError);
            verify(users, never()).find(any(), anyBoolean());
        }
    }

    @Test
    @DisplayName("deletes a resource, and forgets what the other system said about a user")
    void deletes() {
        when(users.findForUpdate(ID)).thenReturn(Optional.of(ANA));
        when(users.delete(ANA, OPERATOR)).thenReturn(Result.ok());

        assertThat(useCase.delete(ResourceType.USER, ID, null, OPERATOR).isSuccess()).isTrue();
        useCase.forget(ID);

        InOrder order = inOrder(users, repository);
        order.verify(users).findForUpdate(ID);
        order.verify(users).delete(ANA, OPERATOR);
        order.verify(repository).forget(ID);
    }
}
