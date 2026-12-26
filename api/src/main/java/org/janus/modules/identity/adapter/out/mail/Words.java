package org.janus.modules.identity.adapter.out.mail;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

final class Words {

    private Words() {
    }

    /**
     * @return the duration as people say it, such as "30 minutes"
     */
    static String of(Duration duration) {
        for (ChronoUnit unit : List.of(ChronoUnit.DAYS, ChronoUnit.HOURS)) {
            long whole = duration.dividedBy(unit.getDuration());
            if (whole > 0 && unit.getDuration().multipliedBy(whole).equals(duration)) {
                return count(whole, unit);
            }
        }
        return count(duration.toMinutes(), ChronoUnit.MINUTES);
    }

    private static String count(long amount, ChronoUnit unit) {
        String name = unit.toString().toLowerCase(Locale.ROOT);
        return amount + " " + (amount == 1 ? name.substring(0, name.length() - 1) : name);
    }
}
