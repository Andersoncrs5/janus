package org.janus.modules.reliability;

import org.janus.shared.domain.deadletter.DeadLetter;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public final class DeadLetterSamples {

    private DeadLetterSamples() {
    }

    public static DeadLetter letter(String queue) {
        return letter(queue, "door", "It is too large");
    }

    public static DeadLetter letter(String queue, String subject, String reason) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        return new DeadLetter(UUID.randomUUID(), queue, "door.opened", subject, "{\"times\": 3}", reason,
                now.minusHours(1), now, "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01");
    }
}
