package org.janus.modules.alert.domain.notice;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * What the users get to know about their accounts, because somebody who got into one would do the same.
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum SecurityNotice {
    PASSWORD_CHANGED(
            "Your password changed",
            "Your account has another password. Every device has to log in again.",
            "If it was not you, reset your password now, and tell the people who run this service."),
    SECOND_FACTOR_ENABLED(
            "Login in two steps is on",
            "From now on your account asks for a code after the password."),
    SECOND_FACTOR_DISABLED(
            "Login in two steps is off",
            "Your account does not ask for a code after the password anymore."),
    RECOVERY_CODES_RENEWED(
            "You have new recovery codes",
            "Your account has new recovery codes. The ones from before do not work anymore."),
    RECOVERY_CODE_USED(
            "One of your recovery codes was used",
            "Somebody used one of your recovery codes in place of the authenticator app. It does not work again."),
    PASSKEY_ADDED(
            "Your account has a new passkey",
            "Whoever has the new passkey can log in without your password."),
    PASSKEY_REMOVED(
            "Your account has a passkey less",
            "One of your passkeys does not work anymore."),
    SOCIAL_LOGIN_ADDED(
            "You can log in with an account at another system",
            "Whoever has the account that was added can log in here with it, without your password.",
            "If it was not you, remove it from your account, choose another password now, and tell the people who run "
                    + "this service."),
    SOCIAL_LOGIN_REMOVED(
            "Your account has a login less",
            "One of the accounts that you have at other systems does not let anybody in here anymore."),
    DEVICE_TRUSTED(
            "Your account trusts another device",
            "For a while nobody has to give a code after the password on the device that was chosen.",
            "If it was not you, throw the device out and choose another password now, and tell the people who run this "
                    + "service."),
    API_KEY_CREATED(
            "Your account has a new API key",
            "Whoever has the new key can act for you, without your password, until somebody revokes it or it expires.",
            "If it was not you, revoke the key and choose another password now, and tell the people who run this service."),
    DATA_COPIED(
            "Somebody got a copy of your data",
            "Your account gave a file with everything that this service knows about you.",
            "If you did not ask for it, choose another password now, and tell the people who run this service."),
    SESSION_COPIED(
            "One of your devices has to log in again",
            "The same login was used in two places, so it does not work in either of them anymore. Somebody may have "
                    + "copied it from your device.",
            "Look for programs that you do not know on your device, and then choose another password.");

    private static final Set<SecurityNotice> URGENT = EnumSet.of(PASSWORD_CHANGED, SECOND_FACTOR_DISABLED,
            RECOVERY_CODE_USED, PASSKEY_ADDED, SOCIAL_LOGIN_ADDED, DATA_COPIED, SESSION_COPIED);

    private final String subject;
    private final String text;
    private final String advice;

    SecurityNotice(String subject, String text) {
        this(subject, text,
                "If it was not you, choose another password now, and tell the people who run this service.");
    }

    /**
     * @return its name for programs, such as {@code password-changed}
     */
    public String template() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * @return whether somebody else may be in the account now, or have a new way into it
     */
    public boolean isUrgent() {
        return URGENT.contains(this);
    }
}
