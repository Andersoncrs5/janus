package org.janus.modules.authentication.application.service.watch;

import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.application.dto.RecognizedDevice;
import org.janus.modules.device.domain.recognition.DeviceState;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.infrastructure.properties.UnusualLoginProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("UnusualLogins")
class UnusualLoginsTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final String CHROME = "Mozilla/5.0 (Windows NT 10.0) Chrome/143.0.0.0 Safari/537.36";
    private static final String CHROME_LATER = "Mozilla/5.0 (Windows NT 10.0) Chrome/149.0.0.0 Safari/537.36";
    private static final String FIREFOX = "Mozilla/5.0 (X11; Linux x86_64; rv:146.0) Gecko/20100101 Firefox/146.0";
    private static final List<ClientInfo> HOME = List.of(
            new ClientInfo("198.51.100.7", CHROME), new ClientInfo("2001:db8:1:2::3", CHROME));

    @Mock
    SessionRepository sessions;

    @Mock
    LoginAttemptRepository attempts;

    private final TestClock clock = new TestClock();

    private UnusualLogins watch(boolean enabled) {
        return new UnusualLogins(sessions, attempts, ConfigMappings.of(UnusualLoginProperties.class,
                Map.of("janus.security.unusual-login.enabled", String.valueOf(enabled))), clock);
    }

    private void history(List<ClientInfo> places, long failures) {
        when(sessions.findPlaces(ANA, clock.now().minusDays(90))).thenReturn(places);
        when(attempts.countFailuresInARow(ANA, clock.now().minusHours(1))).thenReturn(failures);
    }

    private static RecognizedDevice device(DeviceState state, boolean trusted) {
        return new RecognizedDevice(UUID.randomUUID(), null, state, trusted);
    }

    static Stream<Arguments> logins() {
        return Stream.of(
                argumentSet("the same as ever", HOME, 0, "198.51.100.7", CHROME, Set.of()),
                argumentSet("another address of the same provider, after an update", HOME, 0,
                        "198.51.7.201", CHROME_LATER, Set.of()),
                argumentSet("the other kind of address that the home has", HOME, 0,
                        "2001:db8:9::1", CHROME, Set.of()),
                argumentSet("another place", HOME, 0, "203.0.113.9", CHROME, Set.of(LoginOddity.NEW_PLACE)),
                argumentSet("another program", HOME, 0, "198.51.100.7", FIREFOX, Set.of(LoginOddity.NEW_PROGRAM)),
                argumentSet("another program from another place", HOME, 0, "203.0.113.9", FIREFOX,
                        Set.of(LoginOddity.NEW_PLACE, LoginOddity.NEW_PROGRAM)),
                argumentSet("the right password after four wrong ones", HOME, 4, "198.51.100.7", CHROME, Set.of()),
                argumentSet("the right password after five wrong ones", HOME, 5, "198.51.100.7", CHROME,
                        Set.of(LoginOddity.MANY_FAILURES)),
                argumentSet("the first login", List.of(), 0, "203.0.113.9", FIREFOX, Set.of()),
                argumentSet("the first login after five wrong passwords", List.of(), 5, "203.0.113.9", FIREFOX,
                        Set.of(LoginOddity.MANY_FAILURES)));
    }

    @ParameterizedTest
    @MethodSource("logins")
    @DisplayName("says what is not as usual in ")
    void looks(List<ClientInfo> places, long failures, String address, String program, Set<LoginOddity> expected) {
        history(places, failures);

        assertThat(watch(true).look(ANA, new ClientInfo(address, program), device(DeviceState.NEW, false))).isEqualTo(expected);
    }

    @Test
    @DisplayName("looks at nothing when it is turned off")
    void turnedOff() {
        assertThat(watch(false).look(ANA, new ClientInfo("203.0.113.9", FIREFOX), device(DeviceState.COPIED, false))).isEmpty();

        verifyNoInteractions(sessions, attempts);
    }

    static Stream<Arguments> devices() {
        return Stream.of(
                argumentSet("a known device in another place, whose program changed its name",
                        device(DeviceState.KNOWN, false), Set.of(LoginOddity.NEW_PLACE)),
                argumentSet("a trusted device in another place", device(DeviceState.KNOWN, true), Set.of()),
                argumentSet("a copy of a device", device(DeviceState.COPIED, false),
                        Set.of(LoginOddity.NEW_PLACE, LoginOddity.NEW_PROGRAM, LoginOddity.COPIED_DEVICE)),
                argumentSet("a device that the user threw out", device(DeviceState.REVOKED, false),
                        Set.of(LoginOddity.NEW_PLACE, LoginOddity.NEW_PROGRAM, LoginOddity.REVOKED_DEVICE)));
    }

    @ParameterizedTest
    @MethodSource("devices")
    @DisplayName("knows from the device what is not as usual with ")
    void knowsDevices(RecognizedDevice device, Set<LoginOddity> expected) {
        history(HOME, 0);

        assertThat(watch(true).look(ANA, new ClientInfo("203.0.113.9", FIREFOX), device)).isEqualTo(expected);
    }
}
