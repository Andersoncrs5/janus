package org.janus.modules.identity.port.out;

import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.domain.link.LinkPurpose;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface EmailLinkRepository {

    void insert(EmailLink link, String tokenHash, OffsetDateTime expiresAt);

    /**
     * Finds a link of an active account that did not expire. Until the transaction is over, nobody else can use it nor
     * change the user.
     */
    Optional<EmailLink> findForUpdate(LinkPurpose purpose, String tokenHash, OffsetDateTime now);

    void delete(UUID userId, Set<LinkPurpose> purposes);

    void deleteOtherAddresses(UUID userId, String email);
}
