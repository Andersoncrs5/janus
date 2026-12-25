package org.janus.modules.audit.application.service.record;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.port.in.record.ITellAuditStoriesUseCase;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.Refusal;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.Map.entry;
import static java.util.stream.Collectors.joining;

@ApplicationScoped
@RequiredArgsConstructor
public class TellAuditStoriesUseCase implements ITellAuditStoriesUseCase {

    /**
     * What a sentence has of a text that somebody wrote, such as the description of a role.
     */
    private static final int MAX_TEXT = 100;

    private static final Pattern PLACE = Pattern.compile("\\{([A-Za-z]+)}");

    /**
     * {@code {actor}} is who did it, {@code {user}} the user that it is about, {@code {account}} the same unless they
     * did it themselves, and the others are fields of the event.
     */
    private static final Map<String, String> PHRASES = Map.ofEntries(
            entry("user.created", "{actor} created {user}"),
            entry("user.updated", "{actor} changed {account}{changes}"),
            entry("user.activated", "{actor} activated {account}"),
            entry("user.deactivated", "{actor} deactivated {account}"),
            entry("user.deleted", "{actor} deleted {account}"),
            entry("user.erased", "{actor} erased what Janus knew about {account}"),
            entry("user.data-copied", "{actor} took a copy of the data of {account}"),
            entry("user.password-changed", "{actor} changed the password of {account}"),
            entry("user.claimed", "{actor} showed that the mailbox of {account} is theirs, and what let people in "
                    + "before is gone"),
            entry("user.email-verified", "{actor} confirmed the e-mail of {account}"),
            entry("user.email-changed", "{actor} changed the e-mail of {account}"),
            entry("user.mfa-enabled", "{actor} turned the second factor of {account} on"),
            entry("user.mfa-disabled", "{actor} turned the second factor of {account} off"),
            entry("user.recovery-codes-renewed", "{actor} got new recovery codes for {account}"),
            entry("user.recovery-code-used", "{actor} used a recovery code of {account}"),
            entry("user.passkey-added", "{actor} added the passkey {passkeyId} to {account}"),
            entry("user.passkey-removed", "{actor} removed the passkey {passkeyId} of {account}"),
            entry("user.social-login-added", "{actor} added the login with {provider} to {account}"),
            entry("user.social-login-removed", "{actor} removed the login with {provider} of {account}"),
            entry("user.application-allowed", "{actor} let the application {clientId} have {scopes} of {account}"),
            entry("user.application-opened", "{actor} logged in to the application {clientId} with {account}"),
            entry("user.application-closed", "{actor} gave up what the application {clientId} had of {account}"),
            entry("user.application-removed", "{actor} took {account} away from the application {clientId}"),
            entry("user.application-token-reused",
                    "{actor} showed a used token of the application {clientId} for {account} again, so Janus ended it"),
            entry("api-key.created", "{actor} created the API key {keyId} of {account}"),
            entry("api-key.revoked", "{actor} revoked the API key {keyId} of {account}"),
            entry("api-key.expiring", "the API key {keyId} of {user} stops working at {expiresAt}"),
            entry("api-key.refused",
                    "a program with the API key {keyId} of {user} came from where the key does not work: {reason}"),
            entry("session.started", "{user} logged in, with the session {sessionId}"),
            entry("session.impersonated", "{actor} started to act as {user}, with the session {sessionId}: {reason}"),
            entry("session.unusual", "{user} logged in with the session {sessionId}, but not as always: {oddities}"),
            entry("session.ended", "{actor} ended the session {sessionId} of {account}"),
            entry("session.refresh-token-reused",
                    "{actor} showed a used refresh token of {account} again, so Janus ended the session {sessionId}"),
            entry("device.registered", "{user} logged in with a device for the first time: {deviceId}"),
            entry("device.trusted", "{actor} let {account} log in without a second factor with the device {deviceId}"),
            entry("device.trust-ended", "logins as {user} with the device {deviceId} need the second factor again"),
            entry("device.suspected", "somebody else may have the device {deviceId} of {user}: {reason}"),
            entry("device.revoked", "{actor} threw the device {deviceId} of {account} out"),
            entry("device.forgotten", "{actor} deleted the device {deviceId} of {account}"),
            entry("login.refused", "{actor} could not log in as {user}: {reason}"),
            entry("request.refused", "{actor} did not get {method} {path}: {reason}"),
            entry("role.created", "{actor} created the role {subject}"),
            entry("role.updated", "{actor} changed the role {subject}{changes}"),
            entry("role.deleted", "{actor} deleted the role {subject}"),
            entry("permission.created", "{actor} created the permission {subject}"),
            entry("permission.updated", "{actor} changed the permission {subject}{changes}"),
            entry("permission.deleted", "{actor} deleted the permission {subject}"),
            entry("role-permission.created", "{actor} gave the permission {permissionId} to the role {subject}"),
            entry("role-permission.updated",
                    "{actor} changed how the role {subject} has the permission {permissionId}{changes}"),
            entry("role-permission.deleted", "{actor} took the permission {permissionId} from the role {subject}"),
            entry("user-role.created", "{actor} gave the role {roleId} to {account}"),
            entry("user-role.deleted", "{actor} took the role {roleId} from {account}"),
            entry("group.created", "{actor} created the group {subject}"),
            entry("group.updated", "{actor} changed the group {subject}{changes}"),
            entry("group.deleted", "{actor} deleted the group {subject}"),
            entry("group.role-given", "{actor} gave the role {roleId} to everybody in the group {subject}"),
            entry("group.role-taken", "{actor} took the role {roleId} from the group {subject}"),
            entry("group-member.created", "{actor} added {account} to the group {groupId}"),
            entry("group-member.deleted", "{actor} took {account} out of the group {groupId}"),
            entry("oauth-client.created", "{actor} registered the application {clientId}"),
            entry("oauth-client.updated", "{actor} changed the application {clientId}{changes}"),
            entry("oauth-client.deleted", "{actor} deleted the application {clientId}"),
            entry("oauth-client.secret-added", "{actor} created the secret {secretId} of the application {subject}"),
            entry("oauth-client.secret-removed", "{actor} removed the secret {secretId} of the application {subject}"),
            entry("command-result.completed", "{actor} got {command} done with the message {commandId}"),
            entry("command-result.refused",
                    "{actor} did not get {command} done with the message {commandId}: {reason}"),
            entry("signing-key.created", "{actor} created the signing key {subject}"),
            entry("signing-key.revoked", "{actor} revoked the signing key {subject}"),
            entry("audit-log.exported", "{actor} took records of the audit log away"),
            entry("dead-letter.found",
                    "{howMany} messages of these queues could not be delivered, and the operators know: {queues}"),
            entry("dead-letter.resent", "{actor} sent the {letterType} {subject} again, which had not been delivered"),
            entry("dead-letter.discarded",
                    "{actor} threw the {letterType} {subject} away, which had not been delivered"),
            entry("retention.updated", "{actor} changed how long {subject} stays{changes}"),
            entry("job.updated", "{actor} changed the job {subject}{changes}"),
            entry("job.requested", "{actor} started the job {subject}"),
            entry("job.failed", "the job {subject} failed: {reason}"));

    private final JsonCodec json;

    @Override
    public String tell(AuditRecord record) {
        return tell(record.event(), record.actor(), record.subject(), json.fieldsIn(record.data()));
    }

    @Override
    public String tell(DomainEvent event, Provenance provenance) {
        return tell(event.type(), Actor.of(provenance), event.subject(), json.fieldsOf(event));
    }

    @Override
    public String tell(Refusal refusal, Provenance provenance) {
        return tell(refusal.type(), Actor.of(provenance), refusal.subject(), json.fieldsOf(refusal));
    }

    private static String tell(String event, Actor actor, @Nullable String subject, Map<String, Object> data) {
        String phrase = PHRASES.getOrDefault(event, "{actor} caused " + event + " about {subject}");
        String story = PLACE.matcher(phrase).replaceAll(place -> Matcher.quoteReplacement(switch (place.group(1)) {
            case "actor" -> nameOf(actor);
            case "user" -> userNamed(subject);
            case "account" -> isAbout(actor, subject) ? "their own account" : userNamed(subject);
            case "subject" -> textOf(subject);
            case "changes" -> changesIn(data);
            case String field -> textOf(data.get(field));
        }));
        return story.substring(0, 1).toUpperCase(Locale.ROOT) + story.substring(1) + ".";
    }

    private static String nameOf(Actor actor) {
        return switch (actor.type()) {
            case USER -> "the user " + actor.id();
            case API_KEY -> "a program with the key " + actor.credentialId() + " of the user " + actor.id();
            case APPLICATION -> "the application " + actor.id();
            case DELEGATED -> "an application for the user " + actor.id();
            case OPERATOR -> "the user " + actor.id() + ", acting as the user " + actor.actingAs() + ",";
            case ANONYMOUS -> "somebody who had not logged in";
            case SYSTEM -> "Janus";
        };
    }

    private static String userNamed(@Nullable String subject) {
        return subject == null ? "somebody unknown" : "the user " + subject;
    }

    private static boolean isAbout(Actor actor, @Nullable String subject) {
        return actor.type() == Actor.Type.USER && String.valueOf(actor.id()).equals(subject);
    }

    private static String changesIn(Map<String, Object> data) {
        if (data.get("fields") instanceof List<?> fields) {
            return ": " + textOf(fields);
        }
        if (data.get("changes") instanceof List<?> changes) {
            return changes.stream().map(change -> changeOf((Map<?, ?>) change)).collect(joining(", ", ": ", ""));
        }
        return "";
    }

    private static String changeOf(Map<?, ?> change) {
        return change.get("field") + " from " + valueOf(change.get("from")) + " to " + valueOf(change.get("to"));
    }

    private static String valueOf(@Nullable Object value) {
        return value instanceof String text ? '"' + textOf(text) + '"' : textOf(value);
    }

    /**
     * Somebody may have written it, so it must not look like another line of the log.
     */
    private static String textOf(@Nullable Object value) {
        String text = switch (value) {
            case null -> "nothing";
            case List<?> several -> several.stream().map(String::valueOf).collect(joining(", "));
            default -> value.toString();
        };
        String line = text.replaceAll("\\p{Cntrl}", " ");
        return line.length() > MAX_TEXT ? line.substring(0, MAX_TEXT) + "…" : line;
    }
}
