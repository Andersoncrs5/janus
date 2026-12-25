package org.janus.modules.social.application.service.login;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.domain.event.SocialLoginAdded;
import org.janus.modules.social.domain.event.SocialLoginRemoved;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.modules.social.port.out.SocialLoginRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageSocialLoginsUseCase implements IManageSocialLoginsUseCase {

    private static final int MAX_PER_USER = 10;

    private static final Result<SocialLoginEntity> TAKEN =
            Result.<SocialLoginEntity>conflict("Another user logs in with this account").withCode("social_login_taken");
    private static final Map<String, Result<SocialLoginEntity>> ERRORS = Map.of("uk_social_logins_identity", TAKEN);

    private final SocialLoginRepository repository;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    public List<SocialLoginEntity> find(UUID userId) {
        return repository.findByUserId(userId);
    }

    @Override
    @ResultTransaction
    public Result<SocialLoginEntity> add(UUID userId, SocialProfile profile) {
        SocialLoginEntity existing = repository.findByIdentity(profile.provider(), profile.subject()).orElse(null);
        if (existing != null) {
            return existing.getUserId().equals(userId) ? Result.ok(existing) : TAKEN;
        }
        if (repository.findByUserId(userId).size() >= MAX_PER_USER) {
            return Result.<SocialLoginEntity>conflict("There are %d of them already".formatted(MAX_PER_USER))
                    .withCode("too_many_social_logins");
        }
        SocialLoginEntity login = SocialLoginEntity.builder()
                .userId(userId)
                .provider(profile.provider())
                .subject(profile.subject())
                .label(profile.label())
                .build();
        return guard(() -> Result.created(repository.insert(login)), ERRORS).onSuccess(added ->
                events.fire(new SocialLoginAdded(userId, added.getId(), added.getProvider())));
    }

    @Override
    @Transactional
    public Optional<UUID> recognize(SocialProfile profile) {
        return repository.findByIdentity(profile.provider(), profile.subject()).map(login -> {
            login.setLabel(profile.label());
            login.setLastUsedAt(OffsetDateTime.now(clock));
            repository.save(login);
            return login.getUserId();
        });
    }

    /**
     * Deletes it for good, so that the user, or another one, can add the same account again.
     */
    @Override
    @ResultTransaction
    public Result<Void> remove(UUID userId, UUID id) {
        return repository.findByIdForUpdate(id)
                .filter(login -> login.getUserId().equals(userId))
                .map(login -> {
                    repository.deleteForceById(id);
                    events.fire(new SocialLoginRemoved(userId, id, login.getProvider()));
                    return Result.<Void>ok();
                })
                .orElseGet(() -> Result.notFound("Social login not found"));
    }

    @Override
    @Transactional
    public void removeAll(UUID userId) {
        repository.deleteByUserId(userId);
    }
}
