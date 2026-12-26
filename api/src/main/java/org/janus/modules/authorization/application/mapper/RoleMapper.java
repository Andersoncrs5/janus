package org.janus.modules.authorization.application.mapper;

import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.modules.authorization.application.dto.role.UpdateRoleDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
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
public interface RoleMapper {

    RoleDTO toDTO(RoleEntity entity);

    List<RoleDTO> toDTO(List<RoleEntity> entities);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", constant = "0L")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    RoleEntity toEntity(CreateRoleDTO dto);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    void updateEntityFromDto(UpdateRoleDTO dto, @MappingTarget RoleEntity entity);
}
