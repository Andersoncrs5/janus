package org.janus.shared.domain.validations;

import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.metadata.ConstraintDescriptor;
import jakarta.validation.metadata.ElementDescriptor;
import jakarta.validation.metadata.PropertyDescriptor;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import org.janus.support.ApiInputs;
import org.jboss.resteasy.reactive.RestQuery;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Finds the fields that somebody forgot to limit, by sending what is too much for each of them.
 */
@Tag("unit")
@DisplayName("Every field that comes from outside")
class EveryInputTest {

    private static final int TOO_LONG = 200_001;

    /**
     * They are hashed or compared before they go anywhere, so it does not matter what is in them.
     */
    private static final Set<String> SECRETS = Set.of("password", "currentPassword", "token", "mfaToken", "refreshToken",
            "code", "id", "clientDataJSON", "authenticatorData", "signature", "userHandle", "attestationObject");

    /**
     * The use case reads them as addresses, and says better what is wrong.
     */
    private static final Set<String> ADDRESSES =
            Set.of("backchannelLogoutUri", "homePage", "privacyPolicy", "terms");

    /**
     * The cron expression goes to a parser, which refuses everything else.
     */
    private static final Set<String> PARSED = Set.of("cron");

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    private record Input(Class<?> type, Field field) {

        boolean is(Class<?>... types) {
            return Set.of(types).contains(field.getType());
        }

        boolean refuses(Object value) {
            return !VALIDATOR.validateValue(type, field.getName(), value).isEmpty();
        }

        @Override
        public String toString() {
            return type.getName().replaceAll(".*\\.", "") + "." + field.getName();
        }
    }

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    private static Stream<Input> inputs(Class<?>... types) {
        return ApiInputs.bodies().stream()
                .flatMap(type -> Arrays.stream(type.getDeclaredFields())
                        .filter(field -> !Modifier.isStatic(field.getModifiers()))
                        .map(field -> new Input(type, field)))
                .filter(input -> types.length == 0 || input.is(types));
    }

    static Stream<Input> texts() {
        return inputs(String.class);
    }

    static Stream<Input> readable() {
        return texts().filter(input -> !SECRETS.contains(input.field().getName())
                && !ADDRESSES.contains(input.field().getName()) && !PARSED.contains(input.field().getName()));
    }

    static Stream<Input> lists() {
        return inputs().filter(input -> Collection.class.isAssignableFrom(input.field().getType()));
    }

    static Stream<Input> times() {
        return inputs(OffsetDateTime.class);
    }

    static Stream<Input> numbers() {
        return inputs(int.class, long.class, Integer.class, Long.class);
    }

    static Stream<Input> parts() {
        return inputs().filter(input -> ApiInputs.bodies().contains(input.field().getType()));
    }

    @Test
    @DisplayName("is known to this test")
    void known() {
        assertThat(ApiInputs.bodies()).hasSizeGreaterThan(35);
        assertThat(inputs().map(input -> input.field().getType()))
                .as("another type needs another rule, and one like boolean hides what is not there")
                .allMatch(type -> Set.of(String.class, OffsetDateTime.class, UUID.class, Boolean.class,
                        Integer.class).contains(type) || type.isEnum() || Collection.class.isAssignableFrom(type)
                        || ApiInputs.bodies().contains(type));
    }

    @ParameterizedTest
    @MethodSource("texts")
    @DisplayName("is a text that ends somewhere: ")
    void textEnds(Input input) {
        assertThat(input.refuses("a".repeat(TOO_LONG))).isTrue();
        assertThat(input.refuses("1".repeat(TOO_LONG))).isTrue();
    }

    @ParameterizedTest
    @MethodSource("readable")
    @DisplayName("is a text without anything that nobody can see: ")
    void textIsReadable(Input input) {
        assertThat(input.refuses("aaaaaaaaaa\0")).isTrue();
        assertThat(input.refuses("aaaaaaaaaa\u202E")).isTrue();
    }

    @ParameterizedTest
    @MethodSource("lists")
    @DisplayName("is a list that ends somewhere, like each text in it: ")
    void listEnds(Input input) {
        PropertyDescriptor property =
                VALIDATOR.getConstraintsForClass(input.type()).getConstraintsForProperty(input.field().getName());
        assertThat(property.getConstrainedContainerElementTypes()).singleElement().satisfies(element -> {
            if (element.getElementClass().isEnum()) {
                assertThat(input.field().getType()).as("each constant only once").isEqualTo(Set.class);
            } else {
                assertThat(longest(property)).isLessThanOrEqualTo(200);
                assertThat(longest(element)).isLessThanOrEqualTo(2000);
            }
            assertThat(element.getConstraintDescriptors())
                    .as("nothing in it is null")
                    .anyMatch(rule -> rule.getAnnotation() instanceof NotNull || rule.getAnnotation() instanceof NotBlank);
        });
    }

    private static int longest(ElementDescriptor element) {
        return element.getConstraintDescriptors().stream()
                .map(ConstraintDescriptor::getAnnotation)
                .filter(Size.class::isInstance)
                .mapToInt(size -> ((Size) size).max())
                .min().orElse(Integer.MAX_VALUE);
    }

    @ParameterizedTest
    @MethodSource("times")
    @DisplayName("is a time to come, but not one after everybody is gone: ")
    void timeIsNear(Input input) {
        assertThat(input.refuses(OffsetDateTime.now().minusDays(1))).isTrue();
        assertThat(input.refuses(OffsetDateTime.now().plusYears(101))).isTrue();
        assertThat(input.refuses(OffsetDateTime.now().plusYears(99))).isFalse();
    }

    @ParameterizedTest
    @MethodSource("numbers")
    @DisplayName("is a number from one to another: ")
    void numberEnds(Input input) {
        assertThat(input.refuses(Integer.MAX_VALUE)).isTrue();
        assertThat(input.refuses(-1)).isTrue();
    }

    @ParameterizedTest
    @MethodSource("parts")
    @DisplayName("is looked at in all of its parts: ")
    void partIsValid(Input input) {
        assertThat(input.field().isAnnotationPresent(Valid.class)).isTrue();
        assertThat(input.field().isAnnotationPresent(NotNull.class)).isTrue();
    }

    @Test
    @DisplayName("is in a body that has to be there, and that somebody looks at")
    void bodies() {
        assertThat(ApiInputs.parameters().stream().filter(ApiInputs::isBody)).isNotEmpty().allSatisfy(body -> {
            assertThat(body.isAnnotationPresent(Valid.class)).as("@Valid %s", body).isTrue();
            assertThat(body.isAnnotationPresent(NotNull.class)).as("@NotNull %s", body).isTrue();
        });
        assertThat(ApiInputs.parameters().stream().filter(ApiInputs::isFilter)).isNotEmpty().allSatisfy(filter ->
                assertThat(filter.isAnnotationPresent(Valid.class)).as("@Valid %s", filter).isTrue());
    }

    @Test
    @DisplayName("ends somewhere in the address of the request too")
    void query() {
        assertThat(ApiInputs.parameters().stream()
                .filter(parameter -> parameter.getType() == String.class)
                .filter(parameter -> isOfTheApi(parameter.getDeclaringExecutable().getDeclaringClass()))
                .filter(parameter -> parameter.isAnnotationPresent(QueryParam.class)
                        || parameter.isAnnotationPresent(RestQuery.class)))
                .isNotEmpty().allMatch(parameter -> parameter.isAnnotationPresent(Size.class));
    }

    private static boolean isOfTheApi(Class<?> controller) {
        return controller.getAnnotation(Path.class).value().startsWith("/v1");
    }
}
