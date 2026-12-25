package org.janus.shared.infrastructure.openapi;

import jakarta.annotation.Nullable;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.OASFactory;
import org.eclipse.microprofile.openapi.models.Components;
import org.eclipse.microprofile.openapi.models.Operation;
import org.eclipse.microprofile.openapi.models.media.Schema;
import org.janus.shared.infrastructure.web.Answer;
import org.jboss.jandex.DotName;
import org.jboss.jandex.MethodInfo;
import org.jboss.jandex.Type;

/**
 * SmallRye reads the body of an answer from the type of the endpoint only when the status is 200. Here come the ones
 * that create something, or that start it.
 */
record Successes(Components components) {

    private static final String ENVELOPE = Answer.class.getSimpleName();
    private static final String DATA = "data";

    void describe(Operation operation, MethodInfo endpoint) {
        Type answer = answerOf(endpoint.returnType());
        if (answer == null) {
            return;
        }
        operation.getResponses().getAPIResponses().forEach((status, response) -> {
            if (status.startsWith("2") && !"204".equals(status) && response.getContent() == null) {
                response.setContent(OASFactory.createContent().addMediaType(MediaType.APPLICATION_JSON,
                        OASFactory.createMediaType().schema(OASFactory.createSchema().ref(schemaOf(answer)))));
            }
        });
    }

    /**
     * @return the type inside of the envelope, {@code null} when the endpoint does not use one
     */
    @Nullable
    private static Type answerOf(Type returned) {
        Type body = argumentOf(returned);
        return body != null && body.name().equals(DotName.createSimple(Answer.class)) ? argumentOf(body) : null;
    }

    @Nullable
    private static Type argumentOf(Type type) {
        return type.kind() == Type.Kind.PARAMETERIZED_TYPE ? type.asParameterizedType().arguments().getFirst() : null;
    }

    private String schemaOf(Type data) {
        String name = ENVELOPE + data.name().withoutPackagePrefix();
        if (!components.getSchemas().containsKey(name)) {
            Schema envelope = OASFactory.createSchema().addType(Schema.SchemaType.OBJECT);
            components.getSchemas().get(ENVELOPE + Void.class.getSimpleName()).getProperties()
                    .forEach(envelope::addProperty);
            envelope.addProperty(DATA, OASFactory.createSchema().ref(data.name().withoutPackagePrefix()));
            components.addSchema(name, envelope);
        }
        return name;
    }
}
