package org.janus.modules.authorization.application.mapper;

import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.permission.PermissionDTO;
import org.janus.modules.authorization.application.dto.permission.UpdatePermissionDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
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
public interface PermissionMapper {

    PermissionDTO toDTO(PermissionEntity entity);

    List<PermissionDTO> toDTO(List<PermissionEntity> entities);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", constant = "0L")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "isSystem", constant = "false")
    @Mapping(target = "createdBy", ignore = true)
    PermissionEntity toEntity(CreatePermissionDTO dto);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "isSystem", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    void updateEntityFromDto(UpdatePermissionDTO dto, @MappingTarget PermissionEntity entity);
}
