package org.janus.shared.domain.validations;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
@DisplayName("WithinYears")
class WithinYearsTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T00:00:00Z");

    private static final ValidatorFactory FACTORY = Validation.byDefaultProvider().configure()
            .clockProvider(() -> Clock.fixed(NOW.toInstant(), ZoneOffset.UTC)).buildValidatorFactory();

    record Expiry(@WithinYears(10) OffsetDateTime expiresAt) {
    }

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    static Stream<Arguments> times() {
        return Stream.of(
                arguments(null, true),
                arguments(NOW.minusYears(1), true),
                arguments(NOW.plusYears(10), true),
                arguments(NOW.plusYears(10).plusSeconds(1), false),
                arguments(OffsetDateTime.MAX, false));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("times")
    @DisplayName("lets nothing last longer than anybody thinks of, or than the database can count")
    void within(OffsetDateTime time, boolean valid) {
        assertThat(FACTORY.getValidator().validate(new Expiry(time)))
                .extracting(ConstraintViolation::getMessage)
                .isEqualTo(valid ? List.of() : List.of("must be in the next 10 years"));
    }
}
