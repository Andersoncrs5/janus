package org.janus.modules.authentication.application.service.watch;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.application.dto.RecognizedDevice;
import org.janus.modules.device.domain.recognition.DeviceState;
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
     * @param device of the login. The user has it already, or Janus just took it in
     * @return what is not as always, nothing when it is the first login
     */
    public Set<LoginOddity> look(UUID userId, ClientInfo client, RecognizedDevice device) {
        Set<LoginOddity> oddities = EnumSet.noneOf(LoginOddity.class);
        if (!properties.enabled()) {
            return oddities;
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<ClientInfo> places = sessions.findPlaces(userId, now.minus(properties.memory()));
        if (!places.isEmpty()) {
            if (!device.trusted() && places.stream().noneMatch(place -> place.isNear(client))) {
                oddities.add(LoginOddity.NEW_PLACE);
            }
            Program program = Program.of(client.userAgent());
            if (device.state() != DeviceState.KNOWN
                    && places.stream().map(place -> Program.of(place.userAgent())).noneMatch(program::equals)) {
                oddities.add(LoginOddity.NEW_PROGRAM);
            }
        }
        if (attempts.countFailuresInARow(userId, now.minus(properties.failuresWithin())) >= properties.failures()) {
            oddities.add(LoginOddity.MANY_FAILURES);
        }
        switch (device.state()) {
            case COPIED -> oddities.add(LoginOddity.COPIED_DEVICE);
            case REVOKED -> oddities.add(LoginOddity.REVOKED_DEVICE);
            case NEW, KNOWN -> { }
        }
        return oddities;
    }
}
