package org.janus.architecture;

import org.janus.modules.alert.application.service.notice.Notifier;
import org.janus.modules.alert.application.service.notice.RemindOfExpiringKeyUseCase;
import org.janus.modules.alert.application.service.notice.SendNoticeUseCase;
import org.janus.modules.alert.application.service.notice.TellOfDeadLettersUseCase;
import org.janus.modules.alert.application.service.notice.TellOfImpersonationUseCase;
import org.janus.modules.alert.application.service.notice.TellOfUnusualLoginUseCase;
import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.apikey.domain.event.ApiKeyExpiring;
import org.janus.modules.authentication.domain.event.UnusualLogin;
import org.janus.modules.authentication.domain.event.UserImpersonated;
import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.identity.adapter.out.mail.AccountMailQueue;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.notification.domain.message.Channel;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.reliability.domain.event.DeadLettersFound;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.ImpersonationProperties;
import org.janus.shared.infrastructure.properties.LinkProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;

import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@Tag("architecture")
@DisplayName("The guide of the notifications")
class NotificationsGuideTest {

    private static final Pattern ROW =
            Pattern.compile("\\|`([a-z-]+)`\\|(yes|no)\\|[^|]+\\|([^|]*)\\|");

    private static String guide;

    @BeforeAll
    static void readGuide() throws IOException {
        guide = Files.readString(Path.of("docs/NOTIFICATIONS.md")).replaceAll(" *\\| *", "|");
    }

    /**
     * Asks everybody who has something to tell to tell it.
     */
    private static List<Notification> everyNotification() {
        List<Notification> all = new ArrayList<>();
        UserEntity user = UserEntity.builder().email("ana@janus.org").isEmailVerified(true).build();
        Notifier notifier = new Notifier(_ -> Result.ok(user), all::add);
        UUID ana = UUID.randomUUID();

        for (SecurityNotice notice : SecurityNotice.values()) {
            new SendNoticeUseCase(notifier, new TestClock()).execute(ana, notice);
        }
        new RemindOfExpiringKeyUseCase(notifier)
                .execute(new ApiKeyExpiring(ana, UUID.randomUUID(), "janus_Ab12", OffsetDateTime.now()));
        for (LoginOddity oddity : List.of(LoginOddity.NEW_PLACE, LoginOddity.MANY_FAILURES)) {
            new TellOfUnusualLoginUseCase(notifier, new TestClock()).execute(new UnusualLogin(
                    ana, UUID.randomUUID(), Set.of(oddity), new ClientInfo("203.0.113.9", "curl/8")));
        }
        new TellOfImpersonationUseCase(notifier, ConfigMappings.of(ImpersonationProperties.class, Map.of()), new TestClock())
                .execute(new UserImpersonated(ana, UUID.randomUUID(), "Ticket 4512"));
        new TellOfDeadLettersUseCase(_ -> List.of(ana), _ -> Result.ok(user), notifier)
                .execute(new DeadLettersFound(1, List.of("events")));
        AccountMailQueue mail = new AccountMailQueue(all::add, ConfigMappings.of(LinkProperties.class, Map.of(
                "janus.links.reset-password-page", "https://id.janus.org/reset",
                "janus.links.confirm-email-page", "https://id.janus.org/confirm")));
        mail.confirmEmail(ana, "ana@janus.org", "a-token");
        mail.confirmNewEmail(ana, "ana@janus.org", "a-token");
        mail.resetPassword(ana, "ana@janus.org", "a-token");
        mail.invite(ana, "ana@janus.org", "a-token");
        mail.emailChanged(ana, "ana@janus.org");
        return all;
    }

    private record Row(String template, boolean urgent, String facts) {
    }

    @Test
    @DisplayName("has every template, whether it is urgent and what it says, and no template that never comes")
    void templates() {
        List<Row> described = ROW.matcher(guide).results()
                .map(row -> new Row(row.group(1), row.group(2).equals("yes"), row.group(3)))
                .toList();

        assertThat(described).containsExactlyInAnyOrderElementsOf(everyNotification().stream()
                .map(notification -> new Row(notification.template(), notification.urgent(),
                        new TreeSet<>(notification.facts().keySet()).stream()
                                .map(fact -> "`" + fact + "`").collect(joining(", "))))
                .toList());
    }

    @ParameterizedTest
    @EnumSource
    @DisplayName("has the topic of each channel, which the operator may rename or turn off")
    void topics(Channel channel) throws IOException {
        String name = channel.type().substring("notification.".length());
        String variable = "NOTIFY_" + channel.name().toUpperCase(Locale.ROOT);

        assertThat(guide).contains("|`janus." + name + ".notify`|")
                .contains("|`" + variable + "_ENABLED`, `" + variable + "_TOPIC`|");
        assertThat(Files.readString(Path.of("src/main/resources/application.yaml"))).contains(
                "\n      " + name + ":\n"
                        + "        enabled: ${" + variable + "_ENABLED:true}\n"
                        + "        name: ${" + variable + "_TOPIC:janus." + name + ".notify}\n");
    }
}
