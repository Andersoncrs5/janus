package org.janus.modules.audit.application.service.record;

import org.janus.modules.audit.AuditSamples;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.support.EveryEvent;
import org.janus.support.Snapshots;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("TellAuditStoriesUseCase")
class TellAuditStoriesUseCaseTest {

    private static final UUID ANA = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID BOB = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final UUID KEY = UUID.fromString("33333333-3333-4333-8333-333333333333");

    private final TellAuditStoriesUseCase stories = new TellAuditStoriesUseCase(Snapshots.json());

    private String tell(Actor.Type actor, UUID id, String event, Object subject, String data) {
        return stories.tell(AuditSamples.record()
                .actor(new Actor(actor, id, KEY)).event(event)
                .subject(subject == null ? null : subject.toString()).data(data).build());
    }

    static Stream<Arguments> actors() {
        return Stream.of(
                argumentSet("a user", Actor.Type.USER, ANA, "The user " + ANA),
                argumentSet("a program", Actor.Type.API_KEY, ANA,
                        "A program with the key " + KEY + " of the user " + ANA),
                argumentSet("an application", Actor.Type.APPLICATION, ANA, "The application " + ANA),
                argumentSet("an application for a user", Actor.Type.DELEGATED, ANA,
                        "An application for the user " + ANA),
                argumentSet("a stranger", Actor.Type.ANONYMOUS, null, "Somebody who had not logged in"),
                argumentSet("Janus", Actor.Type.SYSTEM, null, "Janus"));
    }

    @ParameterizedTest
    @MethodSource("actors")
    @DisplayName("say who did it: ")
    void who(Actor.Type actor, UUID id, String expected) {
        assertThat(tell(actor, id, "user.deactivated", BOB, "{}"))
                .isEqualTo(expected + " deactivated the user " + BOB + ".");
    }

    @Test
    @DisplayName("say that somebody did it to themselves")
    void themselves() {
        assertThat(tell(Actor.Type.USER, ANA, "user.password-changed", ANA, "{}"))
                .isEqualTo("The user " + ANA + " changed the password of their own account.");
    }

    @Test
    @DisplayName("name what else was involved")
    void otherIds() {
        assertThat(tell(Actor.Type.USER, ANA, "user-role.created", BOB, "{\"roleId\":\"" + KEY + "\"}"))
                .isEqualTo("The user " + ANA + " gave the role " + KEY + " to the user " + BOB + ".");
        assertThat(tell(Actor.Type.USER, ANA, "user.application-allowed", ANA,
                "{\"clientId\":\"shop\",\"scopes\":[\"openid\",\"email\"]}"))
                .isEqualTo("The user " + ANA + " let the application shop have openid, email of their own account.");
    }

    @Test
    @DisplayName("say what an update changed")
    void changes() {
        assertThat(tell(Actor.Type.USER, ANA, "role.updated", KEY, """
                {"changes": [
                    {"field": "name", "from": "Support", "to": "Help desk"},
                    {"field": "isActive", "from": true, "to": false},
                    {"field": "description", "from": null, "to": "Answers"}]}"""))
                .isEqualTo("The user " + ANA + " changed the role " + KEY + ": name from \"Support\" to \"Help desk\", "
                        + "isActive from true to false, description from nothing to \"Answers\".");
        assertThat(tell(Actor.Type.USER, ANA, "user.updated", BOB, "{\"fields\": [\"username\", \"fullName\"]}"))
                .isEqualTo("The user " + ANA + " changed the user " + BOB + ": username, fullName.");
    }

    @Test
    @DisplayName("say what somebody did not get, and why")
    void refusals() {
        assertThat(tell(Actor.Type.ANONYMOUS, null, "login.refused", BOB, "{\"reason\":\"invalid_credentials\"}"))
                .isEqualTo("Somebody who had not logged in could not log in as the user " + BOB
                        + ": invalid_credentials.");
        assertThat(tell(Actor.Type.ANONYMOUS, null, "login.refused", null, "{\"reason\":\"invalid_credentials\"}"))
                .isEqualTo("Somebody who had not logged in could not log in as somebody unknown: invalid_credentials.");
        assertThat(tell(Actor.Type.USER, ANA, "request.refused", null,
                """
                        {"method": "DELETE", "path": "/v1/role/7", "permission": "roles:delete", "reason": "forbidden"}
                        """))
                .isEqualTo("The user " + ANA + " did not get DELETE /v1/role/7: forbidden.");
    }

    @Test
    @DisplayName("stay in one line and short, whatever somebody wrote into a field")
    void oneLine() {
        String story = tell(Actor.Type.USER, ANA, "role.updated", KEY, "{\"changes\": [{\"field\": \"description\", "
                + "\"from\": \"a\\r\\n2030-01-01 INFO Nothing happened\", \"to\": \"" + "b".repeat(500) + "\"}]}");

        assertThat(story).doesNotContain("\n", "\r").contains("from \"a  2030").hasSizeLessThan(400).endsWith("…\".");
    }

    @Test
    @DisplayName("take what somebody wrote as it is, also when it looks like a place for something else")
    void placeholders() {
        assertThat(tell(Actor.Type.USER, ANA, "job.failed", "clean", "{\"reason\":\"no {actor} $1 \\\\\"}"))
                .isEqualTo("The job clean failed: no {actor} $1 \\.");
    }

    static Stream<Arguments> events() {
        return Stream.concat(
                EveryEvent.typesOf(DomainEvent.class).map(type -> argumentSet(type, type)),
                Stream.of("login.refused", "request.refused", "api-key.refused").map(type -> argumentSet(type, type)));
    }

    @ParameterizedTest
    @MethodSource("events")
    @DisplayName("exist for every event: ")
    void every(String event) {
        assertThat(tell(Actor.Type.USER, ANA, event, BOB, "{}")).doesNotContain("{", event).endsWith(".");
    }

    @Test
    @DisplayName("say at least the name of an event that they do not know, as after going back to an older version")
    void unknown() {
        assertThat(tell(Actor.Type.USER, ANA, "door.opened", "7", "{}"))
                .isEqualTo("The user " + ANA + " caused door.opened about 7.");
    }

    @Test
    @DisplayName("tells who really did it when an operator acts as a user")
    void operator() {
        assertThat(stories.tell(AuditSamples.record()
                .actor(new Actor(Actor.Type.OPERATOR, ANA, KEY, BOB)).event("user.updated")
                .subject(BOB.toString()).data("{\"fields\":[\"name\"]}").build()))
                .isEqualTo("The user %s, acting as the user %s, changed the user %s: name.".formatted(ANA, BOB, BOB));
    }
}
