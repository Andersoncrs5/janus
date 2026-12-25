package org.janus.modules.social.port.in.login;

import jakarta.annotation.Nullable;
import org.janus.modules.social.domain.visit.Arrival;
import org.janus.modules.social.domain.visit.Errand;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.shared.domain.result.Result;

import java.net.URI;

public interface IVisitProviderUseCase {

    /**
     * @param browser a secret that only the browser of the person has
     * @return where the browser goes now
     */
    Result<URI> leave(String provider, Errand errand, String browser);

    /**
     * @param browser the same secret, {@code null} when the browser has none
     */
    Result<Arrival> comeBack(String provider, ProviderAnswer answer, @Nullable String browser);
}
