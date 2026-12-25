package org.janus.modules.alert.application.service;

import org.janus.modules.authentication.domain.event.UnusualLogin;
import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.domain.message.Notification.NotificationBuilder;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.authentication.domain.session.LoginOddity.COPIED_DEVICE;
import static org.janus.modules.authentication.domain.session.LoginOddity.MANY_FAILURES;
import static org.janus.modules.authentication.domain.session.LoginOddity.NEW_PLACE;
import static org.janus.modules.authentication.domain.session.LoginOddity.NEW_PROGRAM;
import static org.janus.modules.authentication.domain.session.LoginOddity.REVOKED_DEVICE;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("TellOfUnusualLoginUseCase")
class TellOfUnusualLoginUseCaseTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final ClientInfo FIREFOX = new ClientInfo("203.0.113.9", "Mozilla/5.0 (Windows NT 10.0) Firefox/146.0");

    @Mock
    Notifier notifier;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    TellOfUnusualLoginUseCase useCase;

    @Captor
    ArgumentCaptor<NotificationBuilder> news;

    private Notification toldAfter(Set<LoginOddity> oddities, ClientInfo client) {
        useCase.execute(new UnusualLogin(ANA, UUID.randomUUID(), oddities, client));
        verify(notifier).tell(eq(ANA), news.capture());
        return news.getValue().build();
    }

    static Stream<Arguments> logins() {
        return Stream.of(
                argumentSet("another place", Set.of(NEW_PLACE), false, "You never logged in from there before."),
                argumentSet("another program", Set.of(NEW_PROGRAM), false, "You never used this program before."),
                argumentSet("both", Set.of(NEW_PLACE, NEW_PROGRAM), true,
                        "You never used this program before, and never logged in from there."),
                argumentSet("many failures", Set.of(MANY_FAILURES), true,
                        "Before that, somebody gave the wrong password or code many times."),
                argumentSet("many failures at a new place", Set.of(NEW_PLACE, NEW_PROGRAM, MANY_FAILURES), true,
                        "Before that, somebody gave the wrong password or code many times."),
                argumentSet("a copied device", Set.of(NEW_PROGRAM, COPIED_DEVICE), true,
                        "The program says that it is a device of yours, and it is not: somebody may have copied what "
                                + "your device keeps."),
                argumentSet("a device that was thrown out", Set.of(REVOKED_DEVICE, MANY_FAILURES), true,
                        "It was with a device that you threw out."));
    }

    @ParameterizedTest
    @MethodSource("logins")
    @DisplayName("says what is odd, and does not wait when it looks like somebody else: ")
    void tells(Set<LoginOddity> oddities, boolean suspicious, String reason) {
        assertThat(toldAfter(oddities, FIREFOX))
                .returns(suspicious ? "suspicious-login" : "new-login", Notification::template)
                .returns(suspicious, Notification::urgent)
                .returns(List.of("Somebody logged in to your account with Firefox on Windows, from the address "
                        + "203.0.113.9.", reason, "It happened on 1 January 2030 at 00:00 UTC."), Notification::text)
                .returns(Map.of("occurredAt", clock.now(), "program", "Firefox on Windows",
                        "ipAddress", "203.0.113.9", "oddities", oddities.stream().sorted().toList()),
                        Notification::facts);
    }

    @Test
    @DisplayName("never repeats what the program says about itself, which may be a message of who is in the account")
    void nothingFromOutside() {
        Notification told = toldAfter(Set.of(NEW_PROGRAM), new ClientInfo(null, "Call +1 555 0100 to keep your account"));

        assertThat(told.text().getFirst())
                .isEqualTo("Somebody logged in to your account with another program, from the address unknown.");
        assertThat(told.facts().values()).noneSatisfy(fact ->
                assertThat(fact.toString()).contains("555"));
    }
}
