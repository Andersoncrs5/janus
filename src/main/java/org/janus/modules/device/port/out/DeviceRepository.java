package org.janus.modules.device.port.out;

import jakarta.annotation.Nullable;
import org.janus.modules.device.application.dto.DeviceFilterDTO;
import org.janus.modules.device.application.dto.UserDeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeviceRepository extends GenericRepository<DeviceEntity, UUID> {

    Page<DeviceEntity> findAll(UserDeviceFilterDTO filter);

    /**
     * Only the ones of this user.
     */
    Page<DeviceEntity> findAll(UUID userId, DeviceFilterDTO filter);

    /**
     * The device of somebody else does not exist for the user.
     */
    Optional<DeviceEntity> findOwn(UUID userId, UUID id);

    Optional<DeviceEntity> findOwnForUpdate(UUID userId, UUID id);

    Optional<DeviceEntity> findByToken(UUID userId, String tokenHash);

    Optional<DeviceEntity> findByTokenForUpdate(UUID userId, String tokenHash);

    /**
     * @return whether Janus gave this token to somebody
     */
    boolean existsByToken(String tokenHash);

    /**
     * Records that the device is in use. It leaves out a device that somebody changes right now: this is worth no wait.
     */
    void recordUse(UUID id, @Nullable String ipAddress, OffsetDateTime at);

    /**
     * @return the devices that the user trusted until now
     */
    List<UUID> endTrust(UUID userId, OffsetDateTime now);

    /**
     * Forgets the devices of the user that nobody used for the longest time.
     *
     * @param kept how many stay
     */
    void deleteLeastSeen(UUID userId, int kept);

    void deleteByUserId(UUID userId);
}
