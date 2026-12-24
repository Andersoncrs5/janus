package org.janus.modules.mfa.application.dto.factor;

/**
 * What an authenticator app needs. It cannot be read again after this.
 *
 * @param secret for who types it in the app
 * @param uri    for the QR code, which has the secret too
 */
public record EnrollmentDTO(String secret, String uri) {
}
