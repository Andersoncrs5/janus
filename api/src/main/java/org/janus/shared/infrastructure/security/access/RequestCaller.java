package org.janus.shared.infrastructure.security.access;

import io.opentelemetry.api.trace.Span;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.RequestScoped;
import lombok.Getter;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.security.Caller;
import org.slf4j.MDC;

/**
 * Who makes the current request, as soon as the access control knows. A public endpoint has nobody here, even when the
 * request comes with a token, because nobody looks at it. The pages are public too, but put the user of the browser
 * here, and the endpoints of OAuth 2.0 put the application here.
 * <p>
 * Whoever it is, the trace and every line of the log say so from then on.
 */
@Getter
@RequestScoped
public class RequestCaller {

    private static final String ACTOR = "actor";
    private static final String CREDENTIAL = "credentialId";

    @Nullable
    private Caller caller;

    public void setCaller(@Nullable Caller caller) {
        this.caller = caller;
        if (caller == null) {
            MDC.remove(ACTOR);
            MDC.remove(CREDENTIAL);
            return;
        }
        Actor actor = Actor.of(caller);
        MDC.put(ACTOR, actor.name());
        MDC.put(CREDENTIAL, String.valueOf(actor.credentialId()));
        Span.current()
                .setAttribute("enduser.id", String.valueOf(actor.id()))
                .setAttribute("janus.actor.type", actor.type().name());
        if (actor.actingAs() != null) {
            Span.current().setAttribute("janus.actor.acting_as", actor.actingAs().toString());
        }
    }
}
