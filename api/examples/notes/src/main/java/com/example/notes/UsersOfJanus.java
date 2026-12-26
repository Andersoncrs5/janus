package com.example.notes;

import io.vertx.core.json.JsonObject;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.jboss.logging.Logger;

/**
 * Hears what happens to the users, and forgets who is gone. Nobody has to call this application for that.
 */
@ApplicationScoped
public class UsersOfJanus {

    private static final Logger LOG = Logger.getLogger(UsersOfJanus.class);

    @Inject
    Notes notes;

    /**
     * The same event may come twice. To forget somebody twice does no harm, so there is no need to remember its number.
     */
    @Incoming("users")
    public void hear(String message) {
        JsonObject event = new JsonObject(message);
        if ("org.janus.user.deleted".equals(event.getString("type"))) {
            LOG.infof("The user %s is gone, and so are the notes", event.getString("subject"));
            notes.forget(event.getString("subject"));
        }
    }
}
