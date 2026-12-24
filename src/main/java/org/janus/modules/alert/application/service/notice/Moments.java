package org.janus.modules.alert.application.service.notice;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class Moments {

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("d MMMM uuuu 'at' HH:mm 'UTC'", Locale.ENGLISH);

    private Moments() {
    }

    static String describe(OffsetDateTime moment) {
        return FORMAT.format(moment.withOffsetSameInstant(ZoneOffset.UTC));
    }
}
