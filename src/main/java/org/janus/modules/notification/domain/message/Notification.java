package org.janus.modules.notification.domain.message;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Something that a user has to know. It does not say how they get to know it.
 *
 * @param template  the name of what it is about, such as {@code password-changed}, for who has texts of their own
 * @param email     where the user reads e-mails, {@code null} when nobody proved that the address is theirs
 * @param urgent    whether it is worth to disturb the user, because somebody else may be in the account
 * @param text      why the user gets it
 * @param action    what the user can do now
 * @param advice    what else they should know
 * @param facts     what the text says, for programs
 * @param usefulFor how long it is worth to try, for example until the link in it expires
 */
@Builder
public record Notification(
        String template,
        UUID userId,
        @Nullable String email,
        boolean urgent,
        String subject,
        List<String> text,
        @Nullable Action action,
        List<String> advice,
        Map<String, Object> facts,
        Duration usefulFor
) {

    public Notification {
        facts = facts == null ? Map.of() : Map.copyOf(facts);
    }

    /**
     * @param secret whether the link lets in whoever has it
     */
    public record Action(String label, String link, boolean secret) {
    }

    public boolean hasSecret() {
        return action != null && action.secret();
    }

    /**
     * Leaves out the rest, which has links that must not end in a log.
     */
    @Override
    public String toString() {
        return "Notification[" + template + "]";
    }
}
