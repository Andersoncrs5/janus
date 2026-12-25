package org.janus.modules.authorization.application.mapper;

import org.janus.modules.authorization.application.dto.group.CreateGroupDTO;
import org.janus.modules.authorization.application.dto.group.GroupDTO;
import org.janus.modules.authorization.application.dto.group.GroupMemberDTO;
import org.janus.modules.authorization.application.dto.group.GroupStateDTO;
import org.janus.modules.authorization.application.dto.group.RoleOfGroupDTO;
import org.janus.modules.authorization.application.dto.group.UpdateGroupDTO;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.group.GroupMember;
import org.janus.shared.infrastructure.mapping.CentralMapperConfig;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

@Mapper(
        componentModel = "jakarta",
        config = CentralMapperConfig.class
)
public interface GroupMapper {

    GroupDTO toDTO(GroupEntity entity);

    GroupMemberDTO toDTO(GroupMember member);

    GroupStateDTO toState(GroupEntity entity, List<RoleEntity> roles);

    RoleOfGroupDTO toRoleOfGroup(RoleEntity role);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", constant = "0L")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "externalId", ignore = true)
    @Mapping(target = "isProvisioned", defaultValue = "false")
    GroupEntity toEntity(CreateGroupDTO dto);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "externalId", ignore = true)
    void updateEntityFromDto(UpdateGroupDTO dto, @MappingTarget GroupEntity entity);
}
