package org.janus.modules.authentication.domain.session;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

import java.util.Set;

/**
 * A way to prove who one is, with its name in RFC 8176.
 */
@Getter
@RequiredArgsConstructor
public enum AuthenticationMethod implements EnumValue {

    PASSWORD("pwd", false),
    ONE_TIME_CODE("otp", false),
    PASSKEY("pop", true),
    /**
     * An account at another system. The standard has no name for it, and this is the one that others use.
     */
    FEDERATED("fed", false);

    private final String value;

    /**
     * Whether it is worth two factors: the user has something, and it recognizes them before it is used.
     */
    private final boolean multiFactor;

    /**
     * @return whether these are worth two factors when somebody uses them together. The password and an account at
     *         another system are two ways to give the first one
     */
    public static boolean areMultiFactor(Set<AuthenticationMethod> methods) {
        return methods.contains(ONE_TIME_CODE) && methods.size() > 1
                || methods.stream().anyMatch(AuthenticationMethod::isMultiFactor);
    }
}
