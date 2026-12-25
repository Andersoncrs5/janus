package org.janus.modules.audit.domain.record;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * Who did it.
 *
 * @param id           the user or the application, {@code null} when nobody was authenticated
 * @param credentialId what they proved it with, such as the session
 */
public record Actor(Type type, @Nullable UUID id, @Nullable UUID credentialId) {

    public enum Type {
        /** A person who logged in. */
        USER,
        /** A program with a key of the user. */
        API_KEY,
        /** An application that acts for itself. */
        APPLICATION,
        /** An application that acts for a user. */
        DELEGATED,
        /** Whoever made a request to a public endpoint, such as the login. */
        ANONYMOUS,
        /** Janus itself, in a job or when it starts. */
        SYSTEM
    }

    public static Actor of(Provenance provenance) {
        Caller caller = provenance.caller();
        if (caller != null) {
            return new Actor(typeOf(caller), caller.id(), caller.credentialId());
        }
        return new Actor(provenance.client() == null ? Type.SYSTEM : Type.ANONYMOUS, null, null);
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
