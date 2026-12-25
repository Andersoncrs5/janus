package org.janus.modules.reliability.application.dto.deadletter;

/**
 * @param resent how many are in their queue again
 * @param failed how many could not go, and are still here
 */
public record ResentLettersDTO(int resent, int failed) {
}
