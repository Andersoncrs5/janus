package org.janus.modules.identity.domain.link;

import java.util.UUID;

/**
 * A link that only who reads a mailbox has. Who uses it proves that the mailbox is theirs.
 *
 * @param email the address that it went to
 */
public record EmailLink(UUID userId, LinkPurpose purpose, String email) {
}
