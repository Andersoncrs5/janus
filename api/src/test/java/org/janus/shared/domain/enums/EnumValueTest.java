package org.janus.shared.domain.enums;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.janus.modules.job.domain.RunStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@Tag("unit")
@DisplayName("An enum with values")
class EnumValueTest {

    static Stream<Named<Class<?>>> enums() {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.janus").stream()
                .filter(type -> type.isEnum() && type.isAssignableTo(EnumValue.class))
                .map(JavaClass::reflect)
                .map(type -> Named.of(type.getSimpleName(), type));
    }

    @ParameterizedTest
    @MethodSource("enums")
    @DisplayName("finds every constant by its value")
    <E extends Enum<E> & EnumValue> void roundTrip(Class<E> type) {
        assertThat(type.getEnumConstants()).isNotEmpty().allSatisfy(constant -> {
            assertThat(EnumValue.of(type, constant.getValue())).isSameAs(constant);
            assertThat(EnumValue.find(type, constant.getValue())).containsSame(constant);
        });
    }

    @ParameterizedTest
    @MethodSource("enums")
    @DisplayName("has another value for each constant, without spaces or capital letters where a table keeps it")
    <E extends Enum<E> & EnumValue> void values(Class<E> type) {
        assertThat(type.getEnumConstants()).extracting(EnumValue::getValue)
                .doesNotHaveDuplicates()
                .allMatch(value -> value.matches("[a-zA-Z0-9_:-]+"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "RUNNING", " running", "done"})
    @DisplayName("says which value it does not know")
    void unknownValue(String value) {
        assertThatIllegalArgumentException().isThrownBy(() -> EnumValue.of(RunStatus.class, value))
                .withMessage("Unknown RunStatus: " + value);
        assertThat(EnumValue.find(RunStatus.class, value)).isEmpty();
    }

    @Test
    @DisplayName("looks at the case, because a value is not for people")
    void exactValue() {
        assertThat(EnumValue.of(RunStatus.class, "running")).isEqualTo(RunStatus.RUNNING);
    }
}
