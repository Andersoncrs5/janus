package org.janus.modules.social.application.dto.login;

/**
 * A system with whose accounts people log in.
 *
 * @param id        as it is in the addresses
 * @param name      as people know it
 * @param loginPage where a browser goes to log in with it
 */
public record SocialProviderDTO(String id, String name, String loginPage) {
}
