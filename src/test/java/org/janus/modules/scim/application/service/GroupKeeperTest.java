package org.janus.modules.scim.application.service;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.janus.modules.authorization.application.dto.group.ProvisionGroupDTO;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.port.in.group.IProvisionGroupsUseCase;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.ProvisionedGroup;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.modules.scim.port.out.ScimGroupRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("GroupKeeper")
class GroupKeeperTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UUID ANA = UUID.randomUUID();
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T10:00:00Z");
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final ProvisionedGroup FINANCE =
            new ProvisionedGroup(ID, "Finance", "42", Set.of(ANA), 3, NOW, NOW);

    @Mock
    ScimGroupRepository repository;

    @Mock
    IProvisionGroupsUseCase groups;

    @Spy
    Validator validator = FACTORY.getValidator();

    @InjectMocks
    GroupKeeper keeper;

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    private Resource finance() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(FINANCE));
        return keeper.findForUpdate(ID).orElseThrow();
    }

    @Test
    @DisplayName("shows a group in the words of the protocol")
    void shows() {
        assertThat(finance()).returns(ResourceType.GROUP, Resource::type).returns(3L, Resource::version)
                .returns(Map.of("displayName", "Finance", "externalId", "42", "members",
                        List.of(Map.of("value", ANA.toString(), "type", "User"))), Resource::attributes);
    }

    @Test
    @DisplayName("creates a group with its members")
    void creates() {
        ProvisionGroupDTO wanted = new ProvisionGroupDTO("Finance", "42", Set.of(ANA));
        when(groups.create(wanted, OPERATOR)).thenReturn(Result.created(GroupEntity.builder().id(ID).build()));

        assertThat(keeper.create(finance().attributes(), OPERATOR).getData()).isEqualTo(ID);
        verify(groups).create(wanted, OPERATOR);
    }

    @Test
    @DisplayName("changes a group, and empties it when nobody is mentioned")
    void changes() {
        when(groups.replace(any(), any(), any())).thenReturn(Result.ok(new GroupEntity()));

        assertThat(keeper.change(finance(), Map.of("displayName", "Money"), OPERATOR).isSuccess()).isTrue();
        verify(groups).replace(ID, new ProvisionGroupDTO("Money", null, Set.of()), OPERATOR);
    }

    static Stream<Arguments> invalid() {
        return Stream.of(
                argumentSet("without a name", Map.of(), "displayName"),
                argumentSet("with a name that is too long", Map.of("displayName", "x".repeat(151)), "name"),
                argumentSet("with a group in it", Map.of("displayName", "Finance",
                        "members", List.of(Map.of("value", ANA.toString(), "type", "Group"))), "other groups"),
                argumentSet("with a member who has no id of Janus", Map.of("displayName", "Finance",
                        "members", List.of(Map.of("value", "ana"))), "no user ana"),
                argumentSet("with a member who has no id at all", Map.of("displayName", "Finance",
                        "members", List.of(Map.of("type", "User"))), "no user"));
    }

    @ParameterizedTest
    @MethodSource("invalid")
    @DisplayName("refuses a group ")
    void refuses(Map<String, Object> attributes, String reason) {
        assertThat(keeper.create(attributes, OPERATOR)).returns("invalidValue", Result::getCode)
                .extracting(Result::getError).asString().contains(reason);
        verifyNoInteractions(groups);
    }

    @Test
    @DisplayName("says in the words of the protocol why a group cannot be like that")
    void translates() {
        when(groups.replace(any(), any(), any())).thenReturn(Result.conflict("Another group has this name"),
                Result.badRequest("There is no user"), Result.forbidden("Not yourself"));
        Resource before = finance();

        assertThat(keeper.change(before, before.attributes(), OPERATOR)).returns("uniqueness", Result::getCode);
        assertThat(keeper.change(before, before.attributes(), OPERATOR)).returns("invalidValue", Result::getCode);
        assertThat(keeper.change(before, before.attributes(), OPERATOR)).returns(403, Result::getStatus);
    }

    @Test
    @DisplayName("looks for groups with their members only when somebody wants to see them")
    void finds() {
        ResourceSearch search = new ResourceSearch(null, null, false, 1, 10);
        when(repository.findAll(search, false))
                .thenReturn(Optional.of(new Found<>(1, 1, List.of(FINANCE.withMembers(null)))));
        when(repository.findById(ID, true)).thenReturn(Optional.of(FINANCE));

        assertThat(keeper.findAll(search, false).orElseThrow().items()).singleElement()
                .satisfies(group -> assertThat(group.attributes()).doesNotContainKey("members"));
        assertThat(keeper.find(ID, true).orElseThrow().attributes()).containsKey("members");
    }

    @Test
    @DisplayName("deletes a group")
    void deletes() {
        when(groups.delete(ID)).thenReturn(Result.ok());

        assertThat(keeper.delete(finance(), OPERATOR).isSuccess()).isTrue();
        verify(groups).delete(ID);
    }
}
