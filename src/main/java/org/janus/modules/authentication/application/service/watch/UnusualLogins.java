package org.janus.modules.authentication.application.service.watch;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Program;
import org.janus.shared.infrastructure.properties.UnusualLoginProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Compares a login with the ones before. It asks no other system where an address is, and keeps nothing: the sessions
 * already say where the user was.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class UnusualLogins {

    private final SessionRepository sessions;
    private final LoginAttemptRepository attempts;
    private final UnusualLoginProperties properties;
    private final Clock clock;

    /**
     * @return what is not as always, nothing when it is the first login
     */
    public Set<LoginOddity> look(UUID userId, ClientInfo client) {
        Set<LoginOddity> oddities = EnumSet.noneOf(LoginOddity.class);
        if (!properties.enabled()) {
            return oddities;
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<ClientInfo> places = sessions.findPlaces(userId, now.minus(properties.memory()));
        if (!places.isEmpty()) {
            if (places.stream().noneMatch(place -> place.isNear(client))) {
                oddities.add(LoginOddity.NEW_PLACE);
            }
            Program program = Program.of(client.userAgent());
            if (places.stream().map(place -> Program.of(place.userAgent())).noneMatch(program::equals)) {
                oddities.add(LoginOddity.NEW_PROGRAM);
            }
        }
        if (attempts.countFailuresInARow(userId, now.minus(properties.failuresWithin())) >= properties.failures()) {
            oddities.add(LoginOddity.MANY_FAILURES);
        }
        return oddities;
    }
}
