package org.janus.shared.infrastructure.web.page;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.shared.infrastructure.properties.PublicAddress;

import java.util.Set;

/**
 * Knows which requests come from the pages of this site. The browser sends the cookies of a user with every request, so
 * the pages of another site could act for them (CSRF).
 */
@ApplicationScoped
public class OwnPages {

    private static final Set<String> OWN = Set.of("same-origin", "none");

    private final PublicAddress address;

    @Inject
    public OwnPages(PublicAddress address) {
        this.address = address;
    }

    /**
     * @param site   what the browser says about who started the request (Sec-Fetch-Site), which no page can change. Old
     *               browsers say nothing
     * @param origin where the page is. The programs that are not browsers have none
     */
    boolean sent(@Nullable String site, @Nullable String origin) {
        return site != null ? OWN.contains(site) : origin == null || origin.equals(address.origin());
    }
}
