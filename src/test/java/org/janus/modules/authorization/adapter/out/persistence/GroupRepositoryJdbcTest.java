package org.janus.modules.authorization.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authorization.application.dto.group.GroupFilterDTO;
import org.janus.modules.authorization.application.dto.group.GroupMemberFilterDTO;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.group.GroupMember;
import org.janus.modules.authorization.domain.group.GroupName;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toCollection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@QuarkusTest
@Tag("integration")
@DisplayName("GroupRepositoryJdbc")
class GroupRepositoryJdbcTest extends BaseTest {

    private GroupEntity group;
    private UserEntity user;

    @BeforeEach
    void setUp() {
        group = initGroup();
        user = initUser();
    }

    private List<UUID> found(GroupFilterDTO filter) {
        return groupRepository.findAll(filter).getContent().stream().map(GroupEntity::getId).toList();
    }

    @Nested
    @DisplayName("keeps a group")
    class Groups {

        @Test
        @DisplayName("with everything that it has")
        void everything() {
            String externalId = UUID.randomUUID().toString();
            group.setName("Finance " + externalId);
            group.setDescription("Money");
            group.setIsProvisioned(true);
            group.setExternalId(externalId);

            GroupEntity saved = groupRepository.save(group);

            GroupEntity found = groupRepository.findById(group.getId()).orElseThrow();
            assertThat(found).usingRecursiveComparison().isEqualTo(saved);
            assertThat(found).hasNoNullFieldsOrPropertiesExcept("deletedAt").returns(1L, GroupEntity::getVersion);
        }

        @Test
        @DisplayName("whose name and external id no other one has, whatever the case of the name, until it is gone")
        void unique() {
            group.setExternalId(UUID.randomUUID().toString());
            groupRepository.save(group);
            GroupEntity sameName = GroupEntity.builder().name(group.getName().toUpperCase(Locale.ROOT)).build();
            GroupEntity sameId = GroupEntity.builder().name("Other " + UUID.randomUUID())
                    .externalId(group.getExternalId()).build();

            assertThatExceptionOfType(DataIntegrityViolationException.class)
                    .isThrownBy(() -> groupRepository.insert(sameName))
                    .satisfies(problem -> assertThat(problem.getConstraint()).contains("uk_groups_name_active"));
            assertThatExceptionOfType(DataIntegrityViolationException.class)
                    .isThrownBy(() -> groupRepository.insert(sameId))
                    .satisfies(problem -> assertThat(problem.getConstraint()).contains("uk_groups_external_id_active"));

            groupRepository.deleteById(group.getId());
            assertThat(groupRepository.insert(sameName).getId()).isNotNull();
        }

        @Test
        @DisplayName("and finds it by what it is, who is in it and what it gives")
        void filters() {
            RoleEntity role = initRole();
            GroupEntity other = initGroup(role, user.getId());
            other.setIsProvisioned(true);
            other.setExternalId("id-" + other.getId());
            groupRepository.save(other);

            assertThat(found(GroupFilterDTO.builder().name(other.getName()).build())).containsExactly(other.getId());
            assertThat(found(GroupFilterDTO.builder().externalId("id-" + other.getId()).build()))
                    .containsExactly(other.getId());
            assertThat(found(GroupFilterDTO.builder().memberId(user.getId()).build())).containsExactly(other.getId());
            assertThat(found(GroupFilterDTO.builder().roleId(role.getId()).build())).containsExactly(other.getId());
            assertThat(found(GroupFilterDTO.builder().roleId(role.getId()).isProvisioned(false).build())).isEmpty();
        }
    }

    @Nested
    @DisplayName("knows who is in a group")
    class Members {

        private List<GroupMember> membersOf(GroupEntity group, GroupMemberFilterDTO filter) {
            return groupRepository.findMembers(group.getId(), filter).getContent();
        }

        @Test
        @DisplayName("once each, and who added them")
        void addsOnce() {
            UserEntity operator = initUser();

            assertThat(groupRepository.addMember(group.getId(), user.getId(), operator.getId())).isTrue();
            assertThat(groupRepository.addMember(group.getId(), user.getId(), null)).isFalse();

            assertThat(groupRepository.isMember(group.getId(), user.getId())).isTrue();
            assertThat(groupRepository.isMember(group.getId(), operator.getId())).isFalse();
            assertThat(membersOf(group, new GroupMemberFilterDTO())).singleElement()
                    .returns(group.getId(), GroupMember::groupId)
                    .returns(user.getId(), GroupMember::userId)
                    .returns(operator.getId(), GroupMember::addedById)
                    .satisfies(member -> assertThat(member.createdAt()).isNotNull());
        }

        @Test
        @DisplayName("and finds them by who they are, who added them and when")
        void filters() {
            groupRepository.addMember(group.getId(), user.getId(), user.getId());
            groupRepository.addMember(group.getId(), initUser().getId(), null);
            OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);

            assertThat(membersOf(group, GroupMemberFilterDTO.builder().userId(user.getId()).build())).hasSize(1);
            assertThat(membersOf(group, GroupMemberFilterDTO.builder().addedById(user.getId()).build())).hasSize(1);
            assertThat(membersOf(group, GroupMemberFilterDTO.builder().createdAtMax(tomorrow).build())).hasSize(2);
            assertThat(membersOf(group, GroupMemberFilterDTO.builder().createdAtMin(tomorrow).build())).isEmpty();
        }

        @Test
        @DisplayName("until somebody takes them out of it, or out of all groups")
        void removes() {
            GroupEntity other = initGroup();
            groupRepository.addMember(group.getId(), user.getId(), null);
            groupRepository.addMember(other.getId(), user.getId(), null);

            assertThat(groupRepository.removeMember(group.getId(), user.getId())).isTrue();
            assertThat(groupRepository.removeMember(group.getId(), user.getId())).isFalse();
            assertThat(groupRepository.removeFromAll(user.getId())).containsExactly(other.getId());
            assertThat(groupRepository.removeFromAll(user.getId())).isEmpty();
            assertThat(groupRepository.findById(other.getId())).get().as("it is another version")
                    .returns(1L, GroupEntity::getVersion);
        }

        @Test
        @DisplayName("and changes many of them at once, but adds nobody who does not exist or is gone")
        void manyAtOnce() {
            UserEntity other = initUser();
            UserEntity gone = initUser();
            userRepository.deleteById(gone.getId());
            Set<UUID> strangers = Stream.generate(UUID::randomUUID).limit(1200).collect(toCollection(HashSet::new));
            strangers.addAll(List.of(user.getId(), other.getId(), gone.getId()));

            assertThat(groupRepository.addMembers(group.getId(), strangers, other.getId()))
                    .containsExactlyInAnyOrder(user.getId(), other.getId());
            assertThat(groupRepository.addMembers(group.getId(), Set.of(user.getId()), null)).isEmpty();
            assertThat(groupRepository.findMemberIds(group.getId()))
                    .containsExactlyInAnyOrder(user.getId(), other.getId());

            assertThat(groupRepository.removeMembers(group.getId(), Set.of(user.getId(), gone.getId())))
                    .containsExactly(user.getId());
            assertThat(groupRepository.findMemberIds(group.getId())).containsExactly(other.getId());
            assertThat(groupRepository.addMembers(group.getId(), Set.of(), null)).isEmpty();
        }

        @Test
        @DisplayName("and in which groups a user is, but not in those that are gone")
        void groupsOfUser() {
            GroupEntity gone = initGroup(initRole(), user.getId());
            groupRepository.deleteById(gone.getId());
            groupRepository.addMember(group.getId(), user.getId(), null);

            assertThat(groupRepository.findGroupsOf(user.getId()))
                    .containsExactly(new GroupName(group.getId(), group.getName()));
        }

        @Test
        @DisplayName("and goes through everybody who is in a group, some at a time")
        void inParts() {
            groupRepository.addMember(group.getId(), user.getId(), null);
            groupRepository.addMember(initGroup().getId(), user.getId(), null);
            groupRepository.addMember(group.getId(), initUser().getId(), null);

            List<UUID> all = new ArrayList<>(groupRepository.findUsersInGroups(null, 1));
            for (List<UUID> next = all; !next.isEmpty(); ) {
                next = groupRepository.findUsersInGroups(all.getLast(), 2);
                all.addAll(next);
            }

            assertThat(all).contains(user.getId()).doesNotHaveDuplicates()
                    .isEqualTo(groupRepository.findUsersInGroups(null, Integer.MAX_VALUE));
        }
    }

    @Test
    @DisplayName("knows which roles a group gives, once each, by their slug")
    void roles() {
        String key = UUID.randomUUID().toString();
        RoleEntity second = initRole("B " + key, "b-" + key);
        RoleEntity first = initRole("A " + key, "a-" + key);

        assertThat(groupRepository.addRole(group.getId(), second.getId(), user.getId())).isTrue();
        assertThat(groupRepository.addRole(group.getId(), second.getId(), null)).isFalse();
        assertThat(groupRepository.addRole(group.getId(), first.getId(), null)).isTrue();
        assertThat(roleRepository.findByGroupId(group.getId())).extracting(RoleEntity::getId)
                .containsExactly(first.getId(), second.getId());

        assertThat(groupRepository.removeRole(group.getId(), first.getId())).isTrue();
        assertThat(groupRepository.removeRole(group.getId(), first.getId())).isFalse();
        roleRepository.deleteById(second.getId());
        assertThat(roleRepository.findByGroupId(group.getId())).as("the role is gone").isEmpty();
    }
}
