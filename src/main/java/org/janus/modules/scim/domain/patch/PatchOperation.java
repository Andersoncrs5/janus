package org.janus.modules.scim.domain.patch;

import jakarta.annotation.Nullable;

/**
 * @param path  such as {@code emails[type eq "work"].value}, or {@code null} when the value says what each thing is
 * @param value a text, a number, a boolean, a list or a map
 */
public record PatchOperation(PatchAction action, @Nullable String path, @Nullable Object value) {
}
