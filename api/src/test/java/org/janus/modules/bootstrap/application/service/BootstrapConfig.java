package org.janus.modules.bootstrap.application.service;

import org.janus.shared.infrastructure.properties.BootstrapProperties;
import org.janus.support.ConfigMappings;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class BootstrapConfig {

    private BootstrapConfig() {
    }

    /**
     * Roles {@code master} (everything) and {@code support} ({@code users:*} and {@code roles:read}), permissions
     * {@code users:read}, {@code users:update}, {@code roles:read} and {@code audit:read}.
     */
    static BootstrapProperties sample(Map<String, String> changes) {
        Map<String, String> properties = new HashMap<>(Map.of(
                "janus.bootstrap.master.username", "root",
                "janus.bootstrap.master.email", "root@janus.org",
                "janus.bootstrap.master.full-name", "The Master",
                "janus.bootstrap.master.password", "a good password",
                "janus.bootstrap.master.roles", "master,support"));
        role(properties, 0, "master", "*");
        role(properties, 1, "support", "users:*,roles:read");
        permission(properties, 0, "users:read", "user");
        permission(properties, 1, "users:update", "user");
        permission(properties, 2, "roles:read", "role");
        permission(properties, 3, "audit:read", "audit-log");
        properties.putAll(changes);
        return ConfigMappings.of(BootstrapProperties.class, properties);
    }

    private static void role(Map<String, String> properties, int index, String slug, String permissions) {
        String prefix = "janus.bootstrap.roles[" + index + "].";
        properties.put(prefix + "name", slug.toUpperCase(Locale.ROOT));
        properties.put(prefix + "slug", slug);
        properties.put(prefix + "description", "The role " + slug);
        properties.put(prefix + "permissions", permissions);
    }

    private static void permission(Map<String, String> properties, int index, String slug, String resource) {
        String prefix = "janus.bootstrap.permissions[" + index + "].";
        properties.put(prefix + "name", "Name of " + slug);
        properties.put(prefix + "slug", slug);
        properties.put(prefix + "description", "Description of " + slug);
        properties.put(prefix + "module", "authorization");
        properties.put(prefix + "resource", resource);
        properties.put(prefix + "action", slug.substring(slug.lastIndexOf(':') + 1));
        properties.put(prefix + "risk-level", "HIGH");
    }
}
