package org.janus.modules.authorization.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@DisplayName("UserRoleRepositoryJdbc")
class UserRoleRepositoryJdbcTest extends BaseTest {

    private UserEntity user;
    private RoleEntity role;

    @BeforeEach
    void setUp() {
        user = initUser();
        role = initRole();
    }

    @Test
    @DisplayName("keeps who assigned the role and until when")
    void insertsAndReads() {
        OffsetDateTime expiresAt = OffsetDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MICROS);

        UUID id = userRoleRepository.insert(UserRoleEntity.builder()
                .userId(user.getId()).roleId(role.getId()).expiresAt(expiresAt).assignedById(user.getId())
                .build()).getId();

        UserRoleEntity found = userRoleRepository.findById(id).orElseThrow();
        assertThat(found)
                .returns(user.getId(), UserRoleEntity::getUserId)
                .returns(role.getId(), UserRoleEntity::getRoleId)
                .returns(user.getId(), UserRoleEntity::getAssignedById);
        assertThat(found.getExpiresAt()).isEqualTo(expiresAt);
    }

    @Test
    @DisplayName("updates the assignment unless somebody changed it in the meantime")
    void updates() {
        UserRoleEntity assignment = initUserRole(user.getId(), role.getId(), null);
        UserRoleEntity stale = userRoleRepository.findById(assignment.getId()).orElseThrow();
        OffsetDateTime expiresAt = OffsetDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MICROS);

        assignment.setExpiresAt(expiresAt);
        userRoleRepository.save(assignment);

        assertThat(userRoleRepository.findById(assignment.getId()).orElseThrow().getExpiresAt()).isEqualTo(expiresAt);
        assertThatThrownBy(() -> userRoleRepository.save(stale)).isInstanceOf(OptimisticLockException.class);
    }

    @Test
    @DisplayName("tells an assignment that exists from one that is in force")
    void existence() {
        assertThat(userRoleRepository.existsByUserIdAndRoleId(user.getId(), role.getId())).isFalse();
        assertThat(userRoleRepository.existsActiveByUserIdAndRoleId(user.getId(), role.getId())).isFalse();

        UserRoleEntity assignment = initUserRole(user.getId(), role.getId(), null);
        assertThat(userRoleRepository.existsActiveByUserIdAndRoleId(user.getId(), role.getId())).isTrue();

        assignment.setExpiresAt(OffsetDateTime.now().plusMinutes(1));
        userRoleRepository.save(assignment);
        assertThat(userRoleRepository.existsActiveByUserIdAndRoleId(user.getId(), role.getId())).isTrue();

        assignment.setExpiresAt(OffsetDateTime.now().minusMinutes(1));
        userRoleRepository.save(assignment);
        assertThat(userRoleRepository.existsActiveByUserIdAndRoleId(user.getId(), role.getId())).isFalse();
        assertThat(userRoleRepository.existsByUserIdAndRoleId(user.getId(), role.getId())).isTrue();

        userRoleRepository.deleteById(assignment.getId());
        assertThat(userRoleRepository.existsByUserIdAndRoleId(user.getId(), role.getId())).isFalse();
    }

    @Test
    @DisplayName("lists only the roles in force")
    void rolesInForce() {
        RoleEntity expired = initRole();
        RoleEntity inactive = initRole();
        initUserRole(user.getId(), role.getId(), null);
        initUserRole(user.getId(), expired.getId(), OffsetDateTime.now().minusMinutes(1));
        initUserRole(user.getId(), inactive.getId(), null);
        inactive.setIsActive(false);
        roleRepository.save(inactive);

        assertThat(userRoleRepository.findRolesByUserId(user.getId())).singleElement()
                .returns(role.getId(), RoleEntity::getId)
                .returns(role.getSlug(), RoleEntity::getSlug);
    }
}
