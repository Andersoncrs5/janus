package org.janus.modules.authentication.application.service.refreshtoken;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.refreshtoken.CreateRefreshTokenDTO;
import org.janus.modules.authentication.application.mapper.RefreshTokenMapper;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.port.in.refreshtoken.ICreateRefreshTokenUseCase;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.shared.domain.base64.GeneratorBase64;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.JwtProperties;

import java.time.OffsetDateTime;
import java.util.Map;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
public class CreateRefreshTokenUseCase implements ICreateRefreshTokenUseCase {

    private final RefreshTokenRepository repository;
    private final RefreshTokenMapper mapper;
    private final JwtProperties properties;

    @Inject
    public CreateRefreshTokenUseCase(RefreshTokenRepository repository, RefreshTokenMapper mapper, JwtProperties properties) {
        this.repository = repository;
        this.mapper = mapper;
        this.properties = properties;
    }

    @Override
    public Result<RefreshTokenEntity> execute(CreateRefreshTokenDTO dto) {
        if (dto == null) {
            return Result.badRequest("Refresh token data cannot be null");
        }
        if (dto.sessionId() == null) {
            return Result.badRequest("Session ID cannot be null");
        }
        if (dto.userId() == null) {
            return Result.badRequest("User ID cannot be null");
        }

        RefreshTokenEntity entity = buildEntity(dto);

        return guard(() -> Result.created(repository.insert(entity)), Map.of(
                "fk_refresh_tokens_session", Result.notFound("Session not found with id: '" + dto.sessionId() + "'"),
                "fk_refresh_tokens_user", Result.notFound("User not found with id: '" + dto.userId() + "'"),
                "uk_refresh_tokens_token_hash", Result.conflict("Refresh token hash already exists")));
    }

    private RefreshTokenEntity buildEntity(CreateRefreshTokenDTO dto) {
        RefreshTokenEntity entity = mapper.toEntity(dto);
        if (entity == null) {
            entity = new RefreshTokenEntity();
        }

        if (entity.getSessionId() == null) entity.setSessionId(dto.sessionId());
        if (entity.getUserId() == null) entity.setUserId(dto.userId());
        if (entity.getIsUsed() == null) entity.setIsUsed(false);
        if (entity.getIsRevoked() == null) entity.setIsRevoked(false);
        if (entity.getTokenHash() == null || entity.getTokenHash().isBlank()) {
            entity.setTokenHash(GeneratorBase64.generateRandomBase64Token());
        }
        if (entity.getExpiresAt() == null) {
            entity.setExpiresAt(OffsetDateTime.now().plusMinutes(properties.exp().refresh()));
        }

        return entity;
    }
}
