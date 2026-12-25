package org.janus.modules.reliability;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.janus.shared.domain.command.CommandHandler;
import org.janus.shared.domain.command.Commands;
import org.janus.shared.domain.result.Result;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Only for the tests: a command that fails as often as it is told to, as if Janus had a bug.
 */
@ApplicationScoped
public class FragileCommands implements Commands {

    public static final String TYPE = "org.janus.test.break";

    /**
     * @param failures how many attempts fail before one works
     */
    record Break(@NotNull UUID thing, @NotNull String step, @NotNull @PositiveOrZero Integer failures) {
    }

    private final List<Break> attempts = new CopyOnWriteArrayList<>();

    @Override
    public List<CommandHandler<?>> handlers() {
        return List.of(new CommandHandler<>("test.break", "users:create", Break.class, (what, _) -> attempt(what)));
    }

    private Result<UUID> attempt(Break what) {
        attempts.add(what);
        if (attempts.stream().filter(what::equals).count() <= what.failures()) {
            throw new IllegalStateException("It broke");
        }
        return Result.ok(what.thing());
    }

    /**
     * @return the steps that Janus tried for a thing, in order
     */
    public List<String> attemptsFor(UUID thing) {
        return attempts.stream().filter(attempt -> attempt.thing().equals(thing)).map(Break::step).toList();
    }
}
