package org.janus.modules.notification.application.service.email;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.util.UUID;

/**
 * E-mails have links that reset passwords, and wait in a table. This keeps them safe from who reads it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class EmailContents {

    private final SecretCipherPort cipher;
    private final JsonCodec json;

    public String seal(UUID id, EmailMessage email) {
        return cipher.encrypt(json.write(email), purposeOf(id));
    }

    public EmailMessage open(QueuedEmail queued) {
        return json.read(cipher.decrypt(queued.content(), purposeOf(queued.id())), EmailMessage.class);
    }

    private static String purposeOf(UUID id) {
        return "email:" + id;
    }
}
