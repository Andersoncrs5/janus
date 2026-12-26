package org.janus.modules.authentication.port.out;

import org.janus.modules.authentication.application.dto.session.SessionFilterDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.page.Page;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SessionRepository extends GenericRepository<SessionEntity, UUID> {
    /**
     * Finds the session of this user, if it was not ended and did not expire.
     */
    Optional<SessionEntity> findActive(UUID id, UUID userId, OffsetDateTime now);

    /**
     * Finds a session that was not ended and did not expire, whoever the user is.
     *
     * @param usedSince leaves out a session that nobody used after this
     */
    Optional<SessionEntity> findActiveById(UUID id, OffsetDateTime now, OffsetDateTime usedSince);

    /**
     * Records that the user proved again who they are, if the session was not ended.
     */
    Optional<SessionEntity> authenticate(UUID id, Authentication authentication);

    /**
     * Records that the client used the session, if it was not ended and did not expire.
     *
     * @param usedSince a session that nobody used after this stays as it is
     */
    Optional<SessionEntity> renew(UUID id, ClientInfo client, OffsetDateTime now, OffsetDateTime usedSince);

    /**
     * Records that something other than the user used the session, so where the user was stays as it is.
     */
    void use(UUID id, OffsetDateTime now);

    /**
     * @param usedSince leaves out the sessions that nobody used after this
     * @return the sessions that were not ended and did not expire, the one used last first
     */
    List<SessionEntity> findActiveByUserId(UUID userId, OffsetDateTime now, OffsetDateTime usedSince);

    /**
     * @param usedSince leaves out what the user did not use after this
     * @return from where and with what the user had a session, ended or not
     */
    List<ClientInfo> findPlaces(UUID userId, OffsetDateTime usedSince);

    /**
     * Ends the session of the user, if it is not over yet. This and the methods below return what they ended.
     */
    List<UUID> revoke(UUID id, UUID userId);

    List<UUID> revokeOthers(UUID userId, UUID keptId);

    List<UUID> revokeAllByUserId(UUID userId);

    List<UUID> revokeAllByDeviceId(UUID deviceId);

    /**
     * Ends the sessions in which this operator acts as somebody.
     */
    List<SessionEntity> revokeAllByOperatorId(UUID operatorId);

    /**
     * Ends the active sessions of the user, except the ones used most recently.
     *
     * @param kept how many go on
     */
    List<UUID> revokeLeastUsed(UUID userId, int kept, OffsetDateTime now);

    Page<SessionEntity> findAll(SessionFilterDTO dto);
}
