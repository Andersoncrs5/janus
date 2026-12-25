package org.janus.modules.scim.domain.filter;

/**
 * The text is not a filter, or it is about something that does not exist.
 */
class NotAFilterException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    NotAFilterException(String message) {
        // Whoever wrote the filter gets the message, and nobody needs to know where Janus noticed it
        super(message, null, false, false);
    }
}
