package org.janus.modules.keys.port.in.key;

import java.util.List;
import java.util.Map;

public interface IFindPublicKeysUseCase {

    /**
     * @return the public half of the keys that verify tokens, as JSON Web Keys (RFC 7517)
     */
    List<Map<String, Object>> execute();
}
