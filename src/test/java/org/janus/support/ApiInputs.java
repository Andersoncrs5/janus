package org.janus.support;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.HttpMethod;
import org.janus.shared.domain.command.Commands;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Everything that comes from outside, in the endpoints and in the commands. Also what does not exist yet.
 */
public final class ApiInputs {

    private static final List<Class<?>> CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("org.janus").stream()
            .filter(type -> type.getSimpleName().endsWith("Controller") || type.getSimpleName().endsWith("Commands")
                    || type.getEnclosingClass().map(JavaClass::getSimpleName).orElse("").endsWith("Commands"))
            .<Class<?>>map(JavaClass::reflect)
            .toList();

    private ApiInputs() {
    }

    /**
     * The parameters of all endpoints.
     */
    public static List<Parameter> parameters() {
        return CLASSES.stream()
                .filter(type -> type.getSimpleName().endsWith("Controller"))
                .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
                .filter(ApiInputs::isEndpoint)
                .flatMap(method -> Arrays.stream(method.getParameters()))
                .toList();
    }

    private static boolean isEndpoint(Method method) {
        return Arrays.stream(method.getAnnotations())
                .anyMatch(annotation -> annotation.annotationType().isAnnotationPresent(HttpMethod.class));
    }

    /**
     * @return whether it is the body of a request
     */
    public static boolean isBody(Parameter parameter) {
        return isOwn(parameter.getType()) && !parameter.getType().isEnum() && !isFilter(parameter);
    }

    public static boolean isFilter(Parameter parameter) {
        return parameter.isAnnotationPresent(BeanParam.class);
    }

    /**
     * What has fields and comes as JSON, with what is inside of it.
     */
    public static Set<Class<?>> bodies() {
        Set<Class<?>> bodies = new TreeSet<>(Comparator.comparing(Class::getName));
        Stream.concat(
                parameters().stream().filter(ApiInputs::isBody).map(Parameter::getType),
                CLASSES.stream().filter(type -> type.isRecord() && Commands.class.isAssignableFrom(type.getEnclosingClass()))
        ).forEach(type -> add(type, bodies));
        return bodies;
    }

    private static void add(Class<?> type, Set<Class<?>> bodies) {
        if (bodies.add(type)) {
            Arrays.stream(type.getDeclaredFields())
                    .map(java.lang.reflect.Field::getType)
                    .filter(field -> isOwn(field) && !field.isEnum())
                    .forEach(field -> add(field, bodies));
        }
    }

    private static boolean isOwn(Class<?> type) {
        return type.getName().startsWith("org.janus.");
    }
}
