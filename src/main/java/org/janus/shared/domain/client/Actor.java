package org.janus.shared.domain.client;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * Who did it.
 *
 * @param id           the user or the application, {@code null} when nobody was authenticated
 * @param credentialId what they proved it with, such as the session
 * @param actingAs     the user in whose place an operator did it, {@code null} for all the others
 */
public record Actor(Type type, @Nullable UUID id, @Nullable UUID credentialId, @Nullable UUID actingAs) {

    @Getter
    @RequiredArgsConstructor
    public enum Type implements EnumValue {
        /** A person who logged in. */
        USER("user"),
        /** A program with a key of the user. */
        API_KEY("api_key"),
        /** An application that acts for itself. */
        APPLICATION("application"),
        /** An application that acts for a user. */
        DELEGATED("delegated"),
        /** A person who acts as a user, in a session that only they have. */
        OPERATOR("operator"),
        /** Whoever made a request to a public endpoint, such as the login. */
        ANONYMOUS("anonymous"),
        /** Janus itself, in a job or when it starts. */
        SYSTEM("system");

        private final String value;
    }

    public Actor(Type type, @Nullable UUID id, @Nullable UUID credentialId) {
        this(type, id, credentialId, null);
    }

    public static Actor of(Provenance provenance) {
        if (provenance.caller() != null) {
            return of(provenance.caller());
        }
        return new Actor(provenance.client() == null ? Type.SYSTEM : Type.ANONYMOUS, null, null);
    }

    public static Actor of(Caller caller) {
        return caller.operatorId() == null
                ? new Actor(typeOf(caller), caller.id(), caller.credentialId())
                : new Actor(Type.OPERATOR, caller.operatorId(), caller.credentialId(), caller.userId());
    }

    /**
     * The same in one word, for the log.
     */
    public String name() {
        String name = id == null ? type.name() : type + ":" + id;
        return actingAs == null ? name : name + " as " + Type.USER + ":" + actingAs;
    }

    private static Type typeOf(Caller caller) {
        return switch (caller.type()) {
            case SESSION -> Type.USER;
            case API_KEY -> Type.API_KEY;
            case APPLICATION -> Type.APPLICATION;
            case DELEGATED -> Type.DELEGATED;
        };
    }
}
