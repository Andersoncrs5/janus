package org.janus.modules.retention.port.in;

import org.janus.modules.retention.application.dto.ChangeRetentionDTO;
import org.janus.modules.retention.application.dto.RetentionDTO;
import org.janus.shared.domain.result.Result;

import java.util.List;

public interface IManageRetentionUseCase {

    List<RetentionDTO> findAll();

    Result<RetentionDTO> findByName(String history);

    Result<RetentionDTO> change(String history, ChangeRetentionDTO change);

    /**
     * Forgets what operators chose, so that the settings count again.
     */
    Result<RetentionDTO> reset(String history);
}
