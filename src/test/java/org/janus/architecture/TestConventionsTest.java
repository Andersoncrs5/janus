package org.janus.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.platform.commons.annotation.Testable;

import java.lang.reflect.AnnotatedElement;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Who reads the report of the tests should learn what Janus does, and find the test that broke.
 */
@Tag("unit")
@Tag("architecture")
@DisplayName("The tests")
class TestConventionsTest {

    private static final int MANY = 12;
    private static final Set<String> KINDS = Set.of("unit", "integration");
    private static final Set<String> TOPICS = Set.of("architecture", "contract", "concurrency");

    private static final JavaClasses TESTS = new ClassFileImporter()
            .withImportOption(new ImportOption.OnlyIncludeTests())
            .importPackages("org.janus");

    private static List<? extends Class<?>> classes() {
        return TESTS.stream()
                .filter(type -> !type.isNestedClass() && type.getSimpleName().endsWith("Test"))
                .filter(type -> type.getMethods().stream().anyMatch(TestConventionsTest::isTest)
                        || TESTS.stream().anyMatch(inner -> isInside(inner, type)
                                && inner.getMethods().stream().anyMatch(TestConventionsTest::isTest)))
                .map(JavaClass::reflect)
                .toList();
    }

    private static boolean isInside(JavaClass inner, JavaClass outer) {
        return inner.getEnclosingClass().filter(outer::equals).isPresent();
    }

    private static boolean isTest(JavaMethod method) {
        return method.isMetaAnnotatedWith(Testable.class);
    }

    private static List<String> tagsOf(AnnotatedElement element) {
        return Arrays.stream(element.getAnnotationsByType(Tag.class)).map(Tag::value).toList();
    }

    @Test
    @DisplayName("say in words what they are about")
    void names() {
        methods().that().areMetaAnnotatedWith(Testable.class)
                .should().beAnnotatedWith(DisplayName.class).check(TESTS);
        ArchRuleDefinition.classes().that().areAnnotatedWith(Nested.class)
                .should().beAnnotatedWith(DisplayName.class).check(TESTS);
        assertThat(classes()).hasSizeGreaterThan(400)
                .allMatch(type -> type.isAnnotationPresent(DisplayName.class));
    }

    @Test
    @DisplayName("have a tag that tells whether they need the whole application")
    void kinds() {
        assertThat(classes()).allSatisfy(type -> assertThat(tagsOf(type))
                .contains(type.isAnnotationPresent(QuarkusTest.class) ? "integration" : "unit")
                .filteredOn(KINDS::contains).hasSize(1));
        assertThat(Stream.concat(
                classes().stream(),
                TESTS.stream().flatMap(type -> type.getMethods().stream())
                        .filter(TestConventionsTest::isTest).map(JavaMethod::reflect)))
                .flatExtracting(TestConventionsTest::tagsOf)
                .allMatch(tag -> KINDS.contains(tag) || TOPICS.contains(tag));
    }

    @Test
    @DisplayName("do more than once what depends on who comes first")
    void repeated() {
        methods().that().areAnnotatedWith(RepeatedTest.class)
                .should(ArchCondition.from(describe("have the tag concurrency", (JavaMethod method) ->
                        tagsOf(method.reflect()).contains("concurrency")
                                || tagsOf(method.getOwner().reflect()).contains("concurrency"))))
                .check(TESTS);
    }

    @Test
    @DisplayName("are in groups when there are many of them in a class")
    void groups() {
        assertThat(TESTS.stream()
                .filter(type -> type.getMethods().stream().filter(TestConventionsTest::isTest).count() >= MANY)
                .map(JavaClass::getName))
                .as("put them into @Nested classes")
                .isEmpty();
    }

    @Test
    @DisplayName("check what they got with AssertJ, and never wait for a time that somebody guessed")
    void tools() {
        noClasses().should().dependOnClassesThat().haveFullyQualifiedName("org.junit.jupiter.api.Assertions")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("org.hamcrest.MatcherAssert")
                .orShould().callMethod(Thread.class, "sleep", long.class)
                .orShould().callMethod(Thread.class, "sleep", Duration.class)
                .check(TESTS);
    }
}
