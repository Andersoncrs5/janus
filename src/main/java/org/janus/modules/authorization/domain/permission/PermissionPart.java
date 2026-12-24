package org.janus.modules.authorization.domain.permission;

import jakarta.annotation.Nullable;

import java.util.Locale;

/**
 * The names of the module and of the resource that a permission is about, which each application chooses.
 */
public final class PermissionPart {

    public static final String FORMAT = "[A-Z][A-Z0-9_]*";

    private PermissionPart() {
    }

    /**
     * Writes the names in one way only, so {@code credit-note} and {@code Credit_Note} are the same.
     */
    @Nullable
    public static String normalize(@Nullable String name) {
        return name == null ? null : name.strip().toUpperCase(Locale.ROOT).replace('-', '_');
    }
}
