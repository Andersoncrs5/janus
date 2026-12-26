package org.janus.shared.infrastructure.openapi;

import jakarta.annotation.Nullable;
import org.eclipse.microprofile.openapi.models.Components;
import org.eclipse.microprofile.openapi.models.Operation;
import org.eclipse.microprofile.openapi.models.media.Schema;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * What the fields and the parameters of the API mean. Most of the names mean the same everywhere, so they are explained
 * once, in {@code META-INF/openapi-fields.properties}.
 */
final class FieldMeanings {

    private static final String FILE = "META-INF/openapi-fields.properties";

    private final Properties meanings;

    private FieldMeanings(Properties meanings) {
        this.meanings = meanings;
    }

    static FieldMeanings read() {
        Properties meanings = new Properties();
        ClassLoader classes = Thread.currentThread().getContextClassLoader();
        try (Reader file = new InputStreamReader(classes.getResourceAsStream(FILE), StandardCharsets.UTF_8)) {
            meanings.load(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new FieldMeanings(meanings);
    }

    void explain(Components components) {
        components.getSchemas().forEach((type, schema) -> {
            if (schema.getProperties() != null) {
                schema.getProperties().forEach((field, value) -> explain(type, field, value));
            }
        });
    }

    void explain(Operation operation) {
        if (operation.getParameters() == null) {
            return;
        }
        operation.getParameters().stream()
                .filter(parameter -> parameter.getRef() == null && parameter.getDescription() == null)
                .forEach(parameter -> parameter.setDescription(meanings.getProperty(parameter.getName())));
    }

    private void explain(String type, String field, Schema value) {
        if (value.getDescription() == null) {
            value.setDescription(meaningOf(type, field));
        }
    }

    /**
     * A type that creates, changes or returns a new thing talks about the thing.
     */
    @Nullable
    private String meaningOf(String type, String field) {
        String thing = type.replaceFirst("^(New|Create|Update)", "");
        String envelope = type.replaceFirst("^(Answer|Slice).*", "$1");
        return Stream.of(type, thing, envelope)
                .map(owner -> meanings.getProperty(owner + "." + field))
                .filter(Objects::nonNull)
                .findFirst()
                .orElseGet(() -> meanings.getProperty(field));
    }
}
