package org.janus.shared.infrastructure.openapi;

import jakarta.annotation.Nullable;
import org.eclipse.microprofile.openapi.OASFactory;
import org.eclipse.microprofile.openapi.models.Operation;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Idempotent;
import org.jboss.jandex.AnnotationInstance;
import org.jboss.jandex.AnnotationValue;
import org.jboss.jandex.DotName;
import org.jboss.jandex.MethodInfo;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Who may use an endpoint, as its annotations say.
 *
 * @param permission {@code null} when it needs none
 * @param isOpen     whether the endpoint does not look at who comes
 * @param isPersonal whether only a person who logged in gets in
 * @param isRecent   whether the login has to be recent
 * @param isOnce     whether the same request does not run twice
 * @param hasDevice  whether it recognizes the device of the user
 */
record Entrance(
        @Nullable String permission, boolean isOpen, boolean isPersonal, boolean isRecent, boolean isOnce,
        boolean hasDevice) {

    /**
     * Of what has no method here, because {@code openapi.yaml} describes it.
     */
    static final Entrance OPEN = new Entrance(null, true, false, false, false, false);

    private static final String TOKEN = "token";
    private static final String API_KEY = "apiKey";
    private static final String PERMISSION = "x-required-permission";

    static Entrance of(MethodInfo endpoint, Operation operation) {
        AnnotationInstance needed = endpoint.annotation(DotName.createSimple(RequiresPermission.class));
        AnnotationInstance session = endpoint.annotation(DotName.createSimple(RequiresSession.class));
        boolean isRecent = isRecent(needed) || isRecent(session);
        return new Entrance(
                needed == null ? null : needed.value().asString(),
                needed == null && session == null && operation.getSecurity() == null,
                session != null || isRecent,
                isRecent,
                endpoint.hasAnnotation(DotName.createSimple(Idempotent.class)),
                endpoint.hasAnnotation(DotName.createSimple(KnowsDevice.class)));
    }

    void describe(Operation operation) {
        if (permission != null) {
            operation.addExtension(PERMISSION, permission);
        }
        if (operation.getSecurity() == null) {
            operation.setSecurity(Stream.of(TOKEN, API_KEY)
                    .filter(scheme -> !isOpen && !(isPersonal && scheme.equals(API_KEY)))
                    .map(scheme -> OASFactory.createSecurityRequirement().addScheme(scheme))
                    .toList());
        }
        if (isOnce) {
            operation.addParameter(OASFactory.createParameter().ref("IdempotencyKey"));
        }
        if (hasDevice) {
            operation.addParameter(OASFactory.createParameter().ref("DeviceToken"));
            operation.addParameter(OASFactory.createParameter().ref("DeviceFingerprint"));
        }
        String notes = Stream.of(
                        permission == null ? null : "Needs the permission `" + permission + "`.",
                        isPersonal ? "Only for a person who logged in, not for API keys and applications." : null,
                        isRecent ? "Asks for a recent login: see `POST /v1/auth/step-up`." : null)
                .filter(Objects::nonNull)
                .collect(Collectors.joining(" "));
        operation.setDescription(Stream.of(operation.getDescription(), notes)
                .filter(text -> text != null && !text.isEmpty())
                .collect(Collectors.joining("\n\n")));
    }

    /**
     * How the endpoint answers to who has no valid credential.
     */
    List<String> unauthorized() {
        return isOpen ? List.of() : Stream.of(
                        "There is no credential, or it does not work anymore (`invalid_token`, `invalid_api_key`)",
                        permission == null ? null : "A role waits for a login with a second factor (`mfa_required`)",
                        isRecent ? "The login is not recent (`insufficient_user_authentication`)" : null)
                .filter(Objects::nonNull)
                .toList();
    }

    /**
     * How the endpoint answers to who may not do this.
     */
    List<String> forbidden() {
        return isOpen ? List.of() : Stream.of(
                        permission == null ? null : "The caller does not have the permission `" + permission + "`",
                        isPersonal ? "The caller is not a person who logged in" : null,
                        isPersonal ? null : "The API key does not work from this address (`address_not_allowed`)")
                .filter(Objects::nonNull)
                .toList();
    }

    private static boolean isRecent(@Nullable AnnotationInstance annotation) {
        AnnotationValue recent = annotation == null ? null : annotation.value("recent");
        return recent != null && recent.asBoolean();
    }
}
