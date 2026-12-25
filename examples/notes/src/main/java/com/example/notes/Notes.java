package com.example.notes;

import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In memory, because the example is about the login. A real application has a table with the column {@code owner}, and
 * none with users.
 */
@ApplicationScoped
public class Notes {

    private final List<Note> all = new CopyOnWriteArrayList<>();

    public void write(String owner, String text) {
        all.add(new Note(owner, text, Instant.now()));
    }

    public List<Note> of(String owner) {
        return all.stream().filter(note -> note.owner().equals(owner)).toList();
    }

    public List<Note> all() {
        return List.copyOf(all);
    }

    public void forget(String owner) {
        all.removeIf(note -> note.owner().equals(owner));
    }
}
