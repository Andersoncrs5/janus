package org.janus.modules.notification.adapter.out.mail;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.qute.Variant;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.shared.infrastructure.properties.BrandProperties;

/**
 * The look of all the e-mails.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class EmailLayout {

    private final BrandProperties brand;

    @CheckedTemplate(basePath = "email", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Layout(EmailMessage email, String brand) implements TemplateInstance {
    }

    public String text(EmailMessage email) {
        return render(email, Variant.TEXT_PLAIN);
    }

    public String html(EmailMessage email) {
        return render(email, Variant.TEXT_HTML);
    }

    private String render(EmailMessage email, String contentType) {
        return new Layout(email, brand.name()).setVariant(Variant.forContentType(contentType)).render();
    }
}
