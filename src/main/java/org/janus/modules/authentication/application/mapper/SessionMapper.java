package org.janus.modules.authentication.application.mapper;

import org.janus.modules.authentication.application.dto.session.CreateSessionDTO;
import org.janus.modules.authentication.application.dto.session.SessionDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.shared.infrastructure.mapping.CentralMapperConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(
        componentModel = "jakarta",
        config = CentralMapperConfig.class,
        builder = @org.mapstruct.Builder(disableBuilder = true)
)
public interface SessionMapper {

    SessionDTO toDTO(SessionEntity entity);

    List<SessionDTO> toDTO(List<SessionEntity> entities);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", constant = "0L")
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    SessionEntity toEntity(CreateSessionDTO dto);
}
