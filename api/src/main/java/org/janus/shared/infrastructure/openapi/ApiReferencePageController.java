package org.janus.shared.infrastructure.openapi;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.shared.infrastructure.properties.ApiDocsProperties;
import org.janus.shared.infrastructure.properties.BrandProperties;

import java.nio.charset.StandardCharsets;

/**
 * Shows the description of the API with Scalar. Its script comes with the application, and the page may talk to nobody
 * else, because people try their tokens here.
 */
@Path("/docs")
@RequiredArgsConstructor
public class ApiReferencePageController {

    /**
     * Scalar makes its styles while it runs, so they cannot have a hash.
     */
    private static final String POLICY = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' data:; font-src 'self' data:; connect-src 'self'; base-uri 'none'; form-action 'none'; "
            + "frame-ancestors 'none'";
    private static final MediaType HTML = MediaType.TEXT_HTML_TYPE.withCharset(StandardCharsets.UTF_8.name());

    private final ApiDocsProperties properties;
    private final BrandProperties brand;

    @CheckedTemplate(basePath = "page", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record ApiReference(String brand) implements TemplateInstance {
    }

    @GET
    @PermitAll
    @Produces(MediaType.TEXT_HTML)
    public Response show() {
        if (!properties.enabled()) {
            throw new NotFoundException();
        }
        return Response.ok(new ApiReference(brand.name()).render(), HTML)
                .header("Content-Security-Policy", POLICY)
                .build();
    }
}
