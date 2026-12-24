package org.janus.modules.identity.application.service.link;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.shared.domain.throttle.Throttle;
import org.janus.shared.infrastructure.background.Background;
import org.janus.shared.infrastructure.properties.LinkProperties;
import org.janus.shared.infrastructure.properties.RateLimitProperties;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Answers who asks for a link and is not logged in.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LinkRequests {

    private static final String ADDRESS = "link-address";
    private static final String USER = "link-user";

    private final Throttle throttle;
    private final Background background;
    private final UserRepository users;
    private final LinkProperties properties;

    /**
     * The answer is the same for everybody, and takes as long, because the rest happens after it: whoever asks does not
     * hear whether somebody has an account.
     *
     * @param send sends the link to the user, if there is one with this e-mail
     */
    public Result<Void> request(String email, ClientInfo client, Consumer<UserEntity> send) {
        Optional<Duration> wait =
                throttle.attempt(ADDRESS, client.network(), RateLimitProperties.policyOf(properties.address()));
        if (wait.isPresent()) {
            return Throttle.refusal(wait.get());
        }
        background.run(() -> find(email).ifPresent(send));
        return Result.accepted();
    }

    private Optional<UserEntity> find(String email) {
        RateLimit limit = new RateLimit(properties.maxPerHour(), Duration.ofHours(1));
        return users.findByEmail(email.strip().toLowerCase(Locale.ROOT))
                .filter(UserEntity::getIsActive)
                .filter(user -> throttle.attempt(USER, user.getId().toString(), limit).isEmpty());
    }
}
