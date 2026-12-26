package org.janus.modules.scim.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.scim.domain.filter.FilterParser;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.ProvisionedGroup;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.modules.scim.port.out.ScimGroupRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("ScimGroupRepositoryJdbc")
class ScimGroupRepositoryJdbcTest extends BaseTest {

    @Inject
    ScimGroupRepository repository;

    private GroupEntity given() {
        UUID id = UUID.randomUUID();
        return groupRepository.insert(GroupEntity.builder()
                .name("Given " + id).externalId("x-" + id).isProvisioned(true).build());
    }

    private static ResourceSearch search(String filter) {
        return new ResourceSearch(FilterParser.parse(filter, ResourceType.GROUP.getSchema()).getData(),
                null, false, 1, 10);
    }

    @Test
    @DisplayName("has a group with who is in it, only when somebody wants to know")
    void members() {
        GroupEntity group = given();
        UserEntity user = initUser();
        groupRepository.addMember(group.getId(), user.getId(), null);

        assertThat(repository.findById(group.getId(), true)).get()
                .returns(group.getName(), ProvisionedGroup::name)
                .returns(group.getExternalId(), ProvisionedGroup::externalId)
                .returns(Set.of(user.getId()), ProvisionedGroup::members);
        assertThat(repository.findById(group.getId(), false)).get().returns(null, ProvisionedGroup::members);
        ResourceSearch wanted = search("externalId eq \"%s\"".formatted(group.getExternalId()));
        assertThat(repository.findAll(wanted, true).orElseThrow().items()).singleElement()
                .returns(Set.of(user.getId()), ProvisionedGroup::members);
        assertThat(repository.findAll(wanted, false).orElseThrow().items()).singleElement()
                .returns(null, ProvisionedGroup::members);
    }

    @Test
    @TestTransaction
    @DisplayName("does not know the groups that no other system decides about")
    void others() {
        GroupEntity own = initGroup();
        GroupEntity group = given();

        assertThat(repository.findById(own.getId(), true)).isEmpty();
        assertThat(repository.findByIdForUpdate(own.getId())).isEmpty();
        assertThat(repository.findByIdForUpdate(group.getId())).get().returns(Set.of(), ProvisionedGroup::members);
        assertThat(repository.findAll(search("displayName eq \"%s\"".formatted(own.getName())), true).orElseThrow())
                .returns(0L, Found::total);
    }

    @Test
    @DisplayName("says so when it cannot look for something")
    void impossible() {
        assertThat(repository.findAll(search("members.$ref pr"), true)).isEmpty();
        assertThat(repository.findAll(new ResourceSearch(null,
                ResourceType.GROUP.getSchema().path("members.value").orElseThrow(), false, 1, 10), true)).isEmpty();
    }
}
