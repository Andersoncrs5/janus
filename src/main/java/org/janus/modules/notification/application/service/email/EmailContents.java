package org.janus.modules.notification.application.service.email;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.shared.domain.security.SecretCipherPort;

import java.util.UUID;

/**
 * E-mails have links that reset passwords, and wait in a table. This keeps them safe from who reads it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class EmailContents {

    private final SecretCipherPort cipher;
    private final ObjectMapper json;

    public String seal(UUID id, EmailMessage email) {
        try {
            return cipher.encrypt(json.writeValueAsString(email), purposeOf(id));
        } catch (JsonProcessingException problem) {
            throw new IllegalStateException("E-mail " + id + " cannot be written", problem);
        }
    }

    public EmailMessage open(QueuedEmail queued) {
        try {
            return json.readValue(cipher.decrypt(queued.content(), purposeOf(queued.id())), EmailMessage.class);
        } catch (JsonProcessingException problem) {
            throw new IllegalStateException("E-mail " + queued.id() + " cannot be read", problem);
        }
    }

    private static String purposeOf(UUID id) {
        return "email:" + id;
    }
}
