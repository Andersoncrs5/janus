package org.janus.modules.passkey.application.dto.passkey;

import java.util.List;

/**
 * The passkeys of a user. The first two fields let a page tell the authenticators which ones still work, with
 * {@code PublicKeyCredential.signalAllAcceptedCredentials()}.
 */
public record UserPasskeysDTO(String relyingPartyId, String userHandle, List<PasskeyDTO> passkeys) {
}
