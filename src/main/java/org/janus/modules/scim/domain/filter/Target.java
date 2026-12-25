package org.janus.modules.scim.domain.filter;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.schema.AttributePath;

/**
 * What a change is about, such as {@code emails[type eq "work"].value}.
 *
 * @param path   {@code null} when it is about something that Janus does not know
 * @param filter which of the values, or {@code null} for all of them
 */
public record Target(@Nullable AttributePath path, @Nullable Filter filter) {

    static final Target UNKNOWN = new Target(null, null);
}
