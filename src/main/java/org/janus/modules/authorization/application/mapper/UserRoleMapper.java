package org.janus.modules.authorization.application.mapper;

import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.application.dto.userrole.UserRoleDTO;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.shared.infrastructure.mapping.CentralMapperConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(
        componentModel = "jakarta",
        config = CentralMapperConfig.class
)
public interface UserRoleMapper {

    UserRoleDTO toDTO(UserRoleEntity entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", constant = "0L")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "assignedById", ignore = true)
    UserRoleEntity toEntity(CreateUserRoleDTO dto);


}
