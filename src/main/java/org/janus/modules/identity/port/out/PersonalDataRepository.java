package org.janus.modules.identity.port.out;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything that Janus knows about a user, in all the modules.
 */
public interface PersonalDataRepository {

    /**
     * @param limit how many rows of each kind, the last ones
     * @return the rows by the name of their kind, also the kinds that have none
     */
    Map<String, List<Map<String, Object>>> find(UUID userId, int limit);

    /**
     * Forgets the user. What the law, or the security of the others, lets Janus keep only has the id from then on.
     */
    void erase(UUID userId);
}
