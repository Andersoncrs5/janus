package org.janus.modules.job.domain;

import com.cronutils.model.Cron;
import com.cronutils.model.CronType;
import com.cronutils.model.definition.CronDefinitionBuilder;
import com.cronutils.model.field.CronFieldName;
import com.cronutils.model.field.expression.On;
import com.cronutils.model.time.ExecutionTime;
import com.cronutils.parser.CronParser;
import jakarta.annotation.Nullable;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * When a job runs, as a cron expression with seconds, such as {@code 0 20 3 * * ?}.
 */
public final class CronSchedule {

    private static final CronParser PARSER =
            new CronParser(CronDefinitionBuilder.instanceDefinitionFor(CronType.QUARTZ));

    private final Cron cron;

    private CronSchedule(Cron cron) {
        this.cron = cron;
    }

    /**
     * @throws IllegalArgumentException when it is no schedule for a job, with a message that goes after its name
     */
    public static CronSchedule of(String expression) {
        Cron cron;
        try {
            cron = PARSER.parse(expression).validate();
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "must be a cron expression such as 0 20 3 * * ?, which is every day at 03:20", e);
        }
        if (!(cron.retrieve(CronFieldName.SECOND).getExpression() instanceof On)) {
            throw new IllegalArgumentException("must not run more often than once a minute");
        }
        return new CronSchedule(cron);
    }

    /**
     * @return {@code null} when the time never comes again
     */
    public @Nullable OffsetDateTime next(OffsetDateTime after, ZoneId zone) {
        return ExecutionTime.forCron(cron).nextExecution(after.atZoneSameInstant(zone))
                .map(next -> next.toOffsetDateTime().withOffsetSameInstant(ZoneOffset.UTC))
                .orElse(null);
    }
}
