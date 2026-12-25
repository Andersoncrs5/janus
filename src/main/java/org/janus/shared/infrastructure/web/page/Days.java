package org.janus.shared.infrastructure.web.page;

import jakarta.annotation.Nullable;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Writes dates for people. The hour would depend on where they are, which nobody knows here.
 */
public final class Days {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH);

    private Days() {
    }

    @Nullable
    public static String write(@Nullable OffsetDateTime date) {
        return date == null ? null : FORMAT.format(date);
    }
}
