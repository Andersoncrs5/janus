package org.janus.shared.infrastructure.web.page;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * Something that goes inside the pages, so they need no other file.
 *
 * @param source how the Content-Security-Policy of a page lets in this text and nothing else
 */
record Inline(String text, String source) {

    static Inline of(String resource) {
        try (InputStream stream = Inline.class.getResourceAsStream(resource)) {
            // A browser counts every line break as one character before it checks the hash
            String text = new String(stream.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n").strip();
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return new Inline(text, "'sha256-" + Base64.getEncoder().encodeToString(hash) + "'");
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Cannot read " + resource, e);
        }
    }
}
