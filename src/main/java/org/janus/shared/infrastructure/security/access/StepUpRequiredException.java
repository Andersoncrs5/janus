package org.janus.shared.infrastructure.security.access;

import lombok.Getter;
import org.janus.shared.domain.security.AssuranceLevel;

import java.time.Duration;

/**
 * The user has to prove better who they are before they go on (RFC 9470).
 */
@Getter
public class StepUpRequiredException extends RuntimeException {

    /**
     * Stable name of what is missing.
     */
    private final String code;

    /**
     * What the authentication must be like, as a parameter of the {@code WWW-Authenticate} header.
     */
    private final String requirement;

    private StepUpRequiredException(String code, String detail, String requirement) {
        super(detail);
        this.code = code;
        this.requirement = requirement;
    }

    /**
     * @param maxAge how long ago the user may have proved it
     */
    public static StepUpRequiredException recentLogin(Duration maxAge) {
        return new StepUpRequiredException(
                "insufficient_user_authentication",
                "Confirm who you are before you do this",
                "max_age=\"" + maxAge.toSeconds() + "\"");
    }

    public static StepUpRequiredException secondFactor() {
        return new StepUpRequiredException(
                "mfa_required",
                "One of your roles needs a login with a second factor",
                "acr_values=\"" + AssuranceLevel.TWO_FACTORS.getReference() + "\"");
    }
}
