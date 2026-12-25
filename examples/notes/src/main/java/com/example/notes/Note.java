package com.example.notes;

import java.time.Instant;

/**
 * @param owner the {@code sub} that Janus gave the user. It never changes, and an e-mail does
 */
public record Note(String owner, String text, Instant writtenAt) {
}
