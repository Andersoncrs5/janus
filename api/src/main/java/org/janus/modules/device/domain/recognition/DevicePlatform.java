package org.janus.modules.device.domain.recognition;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

/**
 * What kind of client a device uses.
 */
@Getter
@RequiredArgsConstructor
public enum DevicePlatform implements EnumValue {
    /** A browser, on whatever device. */
    WEB("web"),
    ANDROID("android"),
    IOS("ios"),
    /** An application for computers. */
    DESKTOP("desktop"),
    /** A script, or an application that does not say what it is. */
    OTHER("other");

    private final String value;

    /**
     * @param userAgent what the client says it is, {@code null} when it says nothing
     */
    public static DevicePlatform of(@Nullable String userAgent) {
        if (userAgent == null) {
            return OTHER;
        }
        // It says that it is a browser too
        if (userAgent.contains("Electron/")) {
            return DESKTOP;
        }
        if (userAgent.contains("okhttp/") || userAgent.contains("Dalvik/")) {
            return ANDROID;
        }
        if (userAgent.contains("CFNetwork/")) {
            return IOS;
        }
        return userAgent.startsWith("Mozilla/") ? WEB : OTHER;
    }
}
