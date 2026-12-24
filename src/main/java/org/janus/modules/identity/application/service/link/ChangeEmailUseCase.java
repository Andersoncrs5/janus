package org.janus.modules.identity.application.service.link;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IChangeEmailUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.throttle.Throttle;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ChangeEmailUseCase implements IChangeEmailUseCase {

    private final UserRepository users;
    private final LinkRequests requests;
    private final EmailLinks links;

    /**
     * It is not one transaction, because the limit has its own.
     */
    @Override
    public Result<Void> execute(UUID userId, String newEmail) {
        String email = UserEntity.normalizeEmail(newEmail);
        UserEntity user = users.findById(userId).orElse(null);
        if (user == null) {
            return Result.notFound("User not found");
        }
        if (users.findByEmail(email).isPresent()) {
            return Result.conflict("Email already exists");
        }
        Optional<Duration> wait = requests.attempt(user);
        if (wait.isPresent()) {
            return Throttle.refusal(wait.get());
        }
        links.sendEmailChange(user, email);
        return Result.accepted();
    }
}
