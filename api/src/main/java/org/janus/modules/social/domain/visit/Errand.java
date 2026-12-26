package org.janus.modules.social.domain.visit;

import jakarta.annotation.Nullable;

import java.util.UUID;

/**
 * What a person was about to do when they went to a provider.
 *
 * @param destination   the page of this site where they go on
 * @param staysLoggedIn whether they want to stay logged in after the browser closes
 * @param linkTo        the user who gets a new way to log in, {@code null} when somebody logs in
 */
public record Errand(String destination, boolean staysLoggedIn, @Nullable UUID linkTo) {
}
