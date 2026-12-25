package org.janus.modules.notification.domain.message;

import org.janus.modules.notification.domain.message.Notification.Action;
import org.janus.modules.notification.domain.message.Notification.NotificationBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("Channel")
class ChannelTest {

    private static NotificationBuilder news() {
        return Notification.builder().template("news").email("ana@janus.org");
    }

    static Stream<Arguments> notifications() {
        Action secret = new Action("Go on", "https://id.janus.org/reset?token=abc", true);
        Action page = new Action("Look", "https://id.janus.org/account", false);
        return Stream.of(
                argumentSet("news", news(), Set.of(Channel.EMAIL, Channel.PUSH, Channel.IN_APP)),
                argumentSet("news with a page to look at", news().action(page),
                        Set.of(Channel.EMAIL, Channel.PUSH, Channel.IN_APP)),
                argumentSet("what cannot wait", news().urgent(true),
                        Set.of(Channel.EMAIL, Channel.SMS, Channel.PUSH, Channel.IN_APP)),
                argumentSet("a link that lets in whoever has it", news().action(secret), Set.of(Channel.EMAIL_LINK)),
                argumentSet("such a link, even if it is urgent", news().action(secret).urgent(true),
                        Set.of(Channel.EMAIL_LINK)),
                argumentSet("news for who did not confirm the address", news().email(null),
                        Set.of(Channel.PUSH, Channel.IN_APP)),
                argumentSet("a link for nobody", news().email(null).action(secret), Set.of()));
    }

    @ParameterizedTest
    @MethodSource("notifications")
    @DisplayName("takes only what it is for: ")
    void takes(NotificationBuilder notification, Set<Channel> expected) {
        Set<Channel> channels = Arrays.stream(Channel.values())
                .filter(channel -> channel.takes(notification.build()))
                .collect(Collectors.toSet());

        assertThat(channels).isEqualTo(expected);
    }

    @Test
    @DisplayName("has a kind of message of its own")
    void types() {
        assertThat(Channel.values()).extracting(Channel::type).containsExactly("notification.email",
                "notification.email-link", "notification.sms", "notification.push", "notification.in-app");
    }

    @Test
    @DisplayName("does not show the link in a log")
    void hidesTheLink() {
        Action secret = new Action("Go on", "https://id.janus.org/reset?token=abc", true);

        assertThat(news().action(secret).build()).hasToString("Notification[news]");
    }
}
