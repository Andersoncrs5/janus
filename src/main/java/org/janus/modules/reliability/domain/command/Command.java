package org.janus.modules.reliability.domain.command;

/**
 * What an application asks for in a message.
 *
 * @param id     the application gives it, and never gives it to another command
 * @param source what the application calls itself. Nobody checks it
 * @param type   without the prefix that all types of Janus have
 * @param data   what the command has to say, in JSON
 */
public record Command(String id, String source, String type, String data) {
}
