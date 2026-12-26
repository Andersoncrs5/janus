package org.janus.modules.oauth.application.mapper;

import org.janus.modules.oauth.application.dto.client.OAuthClientDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.infrastructure.mapping.CentralMapperConfig;
import org.mapstruct.BeanMapping;
import org.mapstruct.CollectionMappingStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(
        componentModel = "jakarta",
        config = CentralMapperConfig.class,
        collectionMappingStrategy = CollectionMappingStrategy.TARGET_IMMUTABLE
)
public interface OAuthClientMapper {

    OAuthClientDTO toDTO(OAuthClientEntity client);

    OAuthClientEntity toEntity(OAuthClientSettingsDTO settings);

    /**
     * Replaces all the settings, also with nothing. Who the application is stays the same.
     */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.SET_TO_NULL)
    @Mapping(target = "clientId", ignore = true)
    @Mapping(target = "type", ignore = true)
    void replace(OAuthClientSettingsDTO settings, @MappingTarget OAuthClientEntity client);
}
