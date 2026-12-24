package org.janus.modules.bootstrap.service;

import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.infrastructure.properties.BootstrapProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RolesBootstrap")
class RolesBootstrapTest {

    @Mock
    RoleRepository repository;

    @Captor
    ArgumentCaptor<RoleEntity> role;

    private final BootstrapProperties properties =
            BootstrapConfig.sample(Map.of("janus.bootstrap.roles[1].is-system", "false"));

    private RolesBootstrap step;

    @BeforeEach
    void setUp() {
        step = new RolesBootstrap(properties, repository);
    }

    @Test
    @DisplayName("creates the roles that do not exist, in the order of the configuration")
    void createsRoles() {
        when(repository.findBySlug(any())).thenReturn(Optional.empty());

        step.execute();

        verify(repository, times(2)).insert(role.capture());
        assertThat(role.getAllValues())
                .extracting(RoleEntity::getSlug, RoleEntity::getName, RoleEntity::getDescription,
                        RoleEntity::getIsSystem, RoleEntity::getIsActive)
                .containsExactly(
                        tuple("master", "MASTER", "The role master", true, true),
                        tuple("support", "SUPPORT", "The role support", false, true));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("marks a system role that an older version created without the mark and leaves the others alone")
    void restoresMark() {
        RoleEntity master = RoleEntity.builder().slug("master").name("Renamed by an operator").isSystem(false).build();
        when(repository.findBySlug("master")).thenReturn(Optional.of(master));
        when(repository.findBySlug("support"))
                .thenReturn(Optional.of(RoleEntity.builder().slug("support").isSystem(false).build()));

        step.execute();

        verify(repository).save(role.capture());
        assertThat(role.getValue())
                .isSameAs(master)
                .returns(true, RoleEntity::getIsSystem)
                .returns("Renamed by an operator", RoleEntity::getName);
        verify(repository, never()).insert(any());
    }

    @Test
    @DisplayName("does not write a role that is already right")
    void leavesRolesAlone() {
        when(repository.findBySlug(any()))
                .thenReturn(Optional.of(RoleEntity.builder().slug("master").isSystem(true).build()));

        step.execute();

        verify(repository, times(2)).findBySlug(any());
        verifyNoMoreInteractions(repository);
    }
}
