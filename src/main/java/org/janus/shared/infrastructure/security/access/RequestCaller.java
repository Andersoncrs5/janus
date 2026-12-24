package org.janus.shared.infrastructure.security.access;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.RequestScoped;
import lombok.Getter;
import lombok.Setter;
import org.janus.shared.domain.security.Caller;

/**
 * Who makes the current request, as soon as the access control knows. A public endpoint has nobody here, even when the
 * request comes with a token, because nobody looks at it. The pages are public too, but put the user of the browser
 * here, and the endpoints of OAuth 2.0 put the application here.
 */
@Getter
@Setter
@RequestScoped
public class RequestCaller {

    @Nullable
    private Caller caller;
}
