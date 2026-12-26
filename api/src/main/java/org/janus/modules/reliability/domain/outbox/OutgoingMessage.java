package org.janus.modules.reliability.domain.outbox;

/**
 * Something that is only for the systems that listen to one topic. An event tells everybody what happened.
 *
 * @param type    what kind of message it is, such as {@code notification.email}
 * @param subject who it is about. The messages about the same one arrive in order
 * @param content what it says, which becomes a JSON object
 */
public record OutgoingMessage(String type, String topic, String subject, Object content) {
}
