package org.janus.modules.oauth.domain.client;

public enum ClientType {
    /** Has a server, which keeps a secret. */
    CONFIDENTIAL,
    /** Runs on the device of the user, such as an app or a page, where nothing is a secret. */
    PUBLIC
}
