package com.example.notes;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

import java.util.List;

/**
 * For other systems, with an access token that Janus gave them for this API.
 */
@Path("/api/notes")
public class NotesApi {

    @Inject
    Notes notes;

    @GET
    @RolesAllowed("notes:export")
    public List<Note> all() {
        return notes.all();
    }
}
