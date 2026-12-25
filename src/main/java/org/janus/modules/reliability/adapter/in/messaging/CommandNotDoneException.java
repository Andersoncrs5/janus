package org.janus.modules.reliability.adapter.in.messaging;

/**
 * Says in the headers of a command why it is in another topic now.
 */
class CommandNotDoneException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    CommandNotDoneException(String reason) {
        super(reason, null, false, false);
    }
}
