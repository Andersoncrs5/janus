package org.janus.modules.sso.adapter.in.web;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.visit.Arrival;
import org.janus.modules.social.domain.visit.Errand;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.port.in.login.IVisitProviderUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.web.Responses;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;
import org.janus.shared.infrastructure.web.page.SiteCookies;

import java.net.URI;

/**
 * Takes people to a provider, and knows them again when they come back.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ProviderVisits {

    /**
     * What tells this browser from any other. All its tabs share it.
     */
    private static final String COOKIE = "janus-visit";

    /**
     * In seconds, and longer than a visit may take.
     */
    private static final int COOKIE_LIFETIME = 60 * 60;

    private final IVisitProviderUseCase visits;
    private final SiteCookies cookies;
    private final Pages pages;

    /**
     * @param afterForm whether the user sent a form to get here
     * @param back      where they go if the provider is not there
     */
    Response leave(String provider, Errand errand, boolean afterForm, Link back) {
        String secret = cookies.read(COOKIE).orElseGet(SecretTokens::generate);
        Result<URI> address = visits.leave(provider, errand, secret);
        return address.isSuccess()
                ? Response.fromResponse(pages.leave("One moment", address.getData().toString(), afterForm))
                        .cookie(cookies.write(COOKIE, secret, COOKIE_LIFETIME))
                        .build()
                : refuse(address, back);
    }

    Result<Arrival> comeBack(String provider, ProviderAnswer answer) {
        return visits.comeBack(provider, answer, cookies.read(COOKIE).orElse(null));
    }

    Response refuse(Result<?> result, Link back) {
        return result.getStatus() == 404
                ? Responses.problem(404, result.getError())
                : pages.notice(result.getStatus(), "That did not work", result.getError(), back);
    }
}
