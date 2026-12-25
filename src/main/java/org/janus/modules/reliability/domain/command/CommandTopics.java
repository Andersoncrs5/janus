package org.janus.modules.reliability.domain.command;

import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where commands go that Janus could not do because something was wrong with it. They wait in one topic after the
 * other, each time for longer, and those after them go on meanwhile.
 *
 * @param retries     the names end with how many milliseconds a command waits there
 * @param deadLetters where they end when no wait helped
 */
public record CommandTopics(List<String> retries, String deadLetters) {

    private static final Pattern NAME = Pattern.compile(".+_([0-9]{1,9})");

    public CommandTopics {
        retries = List.copyOf(retries);
        if (retries.isEmpty()) {
            throw new IllegalArgumentException("COMMANDS_RETRY_TOPICS needs at least one topic");
        }
        retries.forEach(CommandTopics::lengthOf);
    }

    /**
     * @return how often a command from this topic waited until now, zero when it is new
     */
    public int waitsIn(String topic) {
        return retries.indexOf(topic) + 1;
    }

    public boolean hasWait(int number) {
        return number <= retries.size();
    }

    /**
     * @param number of the wait, from one
     */
    public String nameOf(int number) {
        return retries.get(number - 1);
    }

    public Duration lengthOf(int number) {
        return lengthOf(nameOf(number));
    }

    private static Duration lengthOf(String topic) {
        Matcher name = NAME.matcher(topic);
        if (!name.matches()) {
            throw new IllegalArgumentException(
                    "COMMANDS_RETRY_TOPICS: " + topic + " must end with _ and the milliseconds to wait");
        }
        return Duration.ofMillis(Long.parseLong(name.group(1)));
    }
}
