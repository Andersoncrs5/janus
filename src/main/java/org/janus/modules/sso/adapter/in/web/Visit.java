package org.janus.modules.sso.adapter.in.web;

import jakarta.annotation.Nullable;

/**
 * What the pages of the login carry from one to the next.
 *
 * @param next where the user goes after the login
 * @param stay whether they want to stay logged in after the browser closes
 */
record Visit(String next, boolean stay) {

    static Visit of(@Nullable String next, @Nullable String stay) {
        return new Visit(Destination.of(next).path(), stay != null);
    }

    Destination destination() {
        return new Destination(next);
    }
}
