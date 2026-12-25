package org.janus.modules.social.domain.visit;

import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.shared.domain.result.Result;

/**
 * Somebody is back from a provider.
 *
 * @param errand  what they were about to do
 * @param profile who they are, or why nobody knows
 */
public record Arrival(Errand errand, Result<SocialProfile> profile) {
}
