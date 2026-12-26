package org.janus.modules.oauth.domain.login;

/**
 * A code that somebody showed.
 *
 * @param uses how many times somebody did it, with this one. After the first one somebody else has the code too
 */
public record UsedCode(AuthorizationCode code, int uses) {
}
