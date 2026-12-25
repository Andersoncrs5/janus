package org.janus.modules.passkey.domain.ceremony;

import java.util.Set;

/**
 * Who the passkeys are for, as WebAuthn calls it: this installation.
 *
 * @param id      the domain that the passkeys belong to
 * @param origins where the pages and the applications that may use the passkeys are
 */
public record RelyingParty(String id, String name, Set<String> origins) {
}
