package org.janus.modules.authorization.application.mapper;

import org.janus.shared.infrastructure.mapping.CentralMapperConfig;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.application.dto.userrole.UserRoleDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(
        componentModel = "jakarta",
        config = CentralMapperConfig.class
)
public interface UserRoleMapper {

    List<RoleDTO> toDTO(List<RoleEntity> entities);

    UserRoleDTO toDTO(UserRoleEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", constant = "0L")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "assignedById", ignore = true)
    UserRoleEntity toEntity(CreateUserRoleDTO dto);


}
