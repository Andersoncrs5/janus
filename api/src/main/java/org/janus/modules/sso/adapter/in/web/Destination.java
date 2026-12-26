package org.janus.modules.sso.adapter.in.web;

import jakarta.annotation.Nullable;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Where a person goes on after the login, which is always a page of this site. Anybody can make a link to the login, so
 * one that goes on to another site would let that site take advantage of the trust in this one.
 *
 * @param path starts with a slash
 */
record Destination(String path) {

    static final Destination ACCOUNT = new Destination("/account");

    /**
     * @param text what the address of the page says. The account of the user takes the place of anything that is not a
     *             page of this site
     */
    static Destination of(@Nullable String text) {
        try {
            URI uri = new URI(String.valueOf(text));
            String path = uri.getRawPath();
            boolean ownPage = uri.getScheme() == null && uri.getRawAuthority() == null
                    && path.startsWith("/") && !path.startsWith("//");
            if (!ownPage) {
                return ACCOUNT;
            }
            return new Destination(uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery());
        } catch (URISyntaxException e) {
            return ACCOUNT;
        }
    }

    /**
     * @return the link to a page that goes on here when it is done
     */
    String after(String page) {
        return page + (page.contains("?") ? "&" : "?") + "continue=" + URLEncoder.encode(path, StandardCharsets.UTF_8);
    }
}
