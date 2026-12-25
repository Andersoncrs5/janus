package org.janus.modules.sso.adapter.in.web;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.social.application.dto.login.SocialProviderDTO;
import org.janus.modules.social.port.in.login.IFindProvidersUseCase;
import org.janus.shared.infrastructure.web.page.Link;

import java.util.List;
import java.util.UUID;

/**
 * The links with which people log in at another system.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ProviderLinks {

    private final IFindProvidersUseCase findProviders;

    List<Link> to(Visit visit) {
        return linksTo(findProviders.all(), visit);
    }

    /**
     * @return only the ones that this user has used before
     */
    List<Link> of(UUID userId, Visit visit) {
        return linksTo(findProviders.of(userId), visit);
    }

    private static List<Link> linksTo(List<SocialProviderDTO> providers, Visit visit) {
        String stay = visit.stay() ? "?stay=yes" : "";
        return providers.stream()
                .map(provider -> new Link("Continue with " + provider.name(),
                        visit.destination().after("/login/with/" + provider.id() + stay)))
                .toList();
    }
}
