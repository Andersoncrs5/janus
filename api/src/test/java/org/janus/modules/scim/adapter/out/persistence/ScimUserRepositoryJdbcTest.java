package org.janus.modules.scim.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.scim.domain.filter.Filter;
import org.janus.modules.scim.domain.filter.Operator;
import org.janus.modules.scim.domain.resource.ProvisionedUser;
import org.janus.modules.scim.domain.resource.ProvisionedUser.GroupOfUser;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.resource.UserProfile;
import org.janus.modules.scim.domain.schema.AttributePath;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.modules.scim.port.out.ScimUserRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.list;

@QuarkusTest
@Tag("integration")
@DisplayName("ScimUserRepositoryJdbc")
class ScimUserRepositoryJdbcTest extends BaseTest {

    @Inject
    ScimUserRepository repository;

    private static UserProfile profileOf(UserEntity user) {
        return UserProfile.builder().userName("Name-" + user.getId()).email(user.getEmail()).fullName(user.getFullName())
                .externalId("x-" + user.getId()).givenName("Ana").familyName("Souza").active(user.getIsActive()).build();
    }

    @Test
    @DisplayName("shows a user by the e-mail until another system says something about them")
    void remembers() {
        UserEntity user = initUser();
        ProvisionedUser before = repository.findById(user.getId(), true).orElseThrow();
        assertThat(before.profile()).returns(user.getEmail(), UserProfile::userName)
                .returns(null, UserProfile::externalId);
        assertThat(before.groups()).isEmpty();

        repository.remember(user.getId(), profileOf(user));
        ProvisionedUser after = repository.findById(user.getId(), true).orElseThrow();
        assertThat(after.profile()).isEqualTo(profileOf(user));
        assertThat(after.version()).isEqualTo(before.version() + 1);

        repository.remember(user.getId(), profileOf(user).toBuilder().externalId(null).build());
        assertThat(repository.findById(user.getId(), false).orElseThrow())
                .returns(before.version() + 2, ProvisionedUser::version)
                .extracting(ProvisionedUser::profile).returns(null, UserProfile::externalId);

        repository.forget(user.getId());
        assertThat(repository.findById(user.getId(), true)).contains(before);
    }

    @Test
    @DisplayName("knows the names that others have, whatever their capital letters")
    void names() {
        UserEntity user = initUser();
        UserEntity other = initUser();
        repository.remember(user.getId(), profileOf(user));

        assertThat(repository.isNameTaken("NAME-" + user.getId(), null)).isTrue();
        assertThat(repository.isNameTaken("NAME-" + user.getId(), other.getId())).isTrue();
        assertThat(repository.isNameTaken("NAME-" + user.getId(), user.getId())).isFalse();
        assertThat(repository.isNameTaken(user.getEmail().toUpperCase(Locale.ROOT), other.getId()))
                .as("the e-mail of who has another name").isTrue();
        assertThat(repository.isNameTaken(other.getEmail(), user.getId())).as("the e-mail of who has none").isTrue();
        assertThat(repository.isNameTaken("nobody-" + user.getId(), null)).isFalse();
    }

    @Test
    @DisplayName("keeps the names and the ids of the other system apart")
    void unique() {
        UserEntity user = initUser();
        UserEntity other = initUser();
        repository.remember(user.getId(), profileOf(user));

        assertThatThrownBy(() -> repository.remember(other.getId(),
                profileOf(other).toBuilder().userName("name-" + user.getId()).build()))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("uk_scim_users_user_name");
        assertThatThrownBy(() -> repository.remember(other.getId(),
                profileOf(other).toBuilder().externalId("x-" + user.getId()).build()))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("uk_scim_users_external_id");
    }

    @Test
    @DisplayName("has the groups of the other system, and not the ones of Janus, only when somebody wants them")
    void groups() {
        UserEntity user = initUser();
        GroupEntity own = initGroup();
        GroupEntity given = groupRepository.insert(GroupEntity.builder()
                .name("Given " + user.getId()).isProvisioned(true).build());
        List.of(own, given).forEach(group -> groupRepository.addMember(group.getId(), user.getId(), null));
        AttributePath id = ResourceType.USER.getSchema().path("id").orElseThrow();
        Filter filter = new Filter.Comparison(id, Operator.EQUAL, user.getId().toString());
        ResourceSearch search = new ResourceSearch(filter, null, false, 1, 10);

        assertThat(repository.findAll(search, true).orElseThrow().items()).singleElement()
                .extracting(ProvisionedUser::groups).asInstanceOf(list(GroupOfUser.class))
                .containsExactly(new GroupOfUser(given.getId(), given.getName()));
        assertThat(repository.findAll(search, false).orElseThrow().items()).singleElement()
                .extracting(ProvisionedUser::groups).asInstanceOf(list(GroupOfUser.class)).isEmpty();
    }

    @Test
    @TestTransaction
    @DisplayName("locks only who is still there")
    void locks() {
        UserEntity user = initUser();

        assertThat(repository.findByIdForUpdate(user.getId())).get().returns(user.getId(), ProvisionedUser::id);
        assertThat(repository.findByIdForUpdate(UUID.randomUUID())).isEmpty();
    }
}
