package org.janus.modules.mfa.application.dto.factor;

import java.util.List;

/**
 * Codes that work once each in the place of the ones of the app. They cannot be read again after this.
 */
public record RecoveryCodesDTO(List<String> recoveryCodes) {
}
