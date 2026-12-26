package org.janus.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static java.util.stream.Collectors.toCollection;
import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Who knows one module knows them all: each has the layout of docs/ARCHITECTURE.md, and only what it needs of it.
 */
@Tag("unit")
@Tag("architecture")
@DisplayName("Every module")
class ModuleLayoutTest {

    private static final String MODULES = "org.janus.modules.";

    /**
     * Where a class may be. {@code topic} is a word of the module, for one that looks after several things.
     */
    private static final Pattern PLACES = Pattern.compile(String.join("|",
            "adapter\\.in\\.(event|messaging|schedule|security|web)",
            "adapter\\.out\\.(http|login|mail|messaging|persistence|provider|webauthn)",
            "application\\.(dto|service)(\\.topic)?",
            "application\\.mapper",
            "domain(\\.topic)?",
            "port\\.in(\\.topic)?",
            "port\\.out").replace("topic", "[a-z]+"));

    private static JavaClasses production;

    @BeforeAll
    static void importClasses() {
        production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.janus.modules");
    }

    static Set<String> modules() {
        return new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.janus.modules").stream()
                .map(ModuleLayoutTest::moduleOf)
                .collect(toCollection(TreeSet::new));
    }

    private static String moduleOf(JavaClass type) {
        return type.getPackageName().substring(MODULES.length()).split("\\.")[0];
    }

    private static Stream<String> packagesOf(String module) {
        return production.stream()
                .filter(type -> moduleOf(type).equals(module))
                .map(type -> type.getPackageName().substring((MODULES + module + ".").length()))
                .distinct();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modules")
    @DisplayName("has a domain, an application, ports and adapters, and no other place for a class")
    void hasTheSameLayers(String module) {
        assertThat(packagesOf(module)).allMatch(PLACES.asMatchPredicate(), "is a place of docs/ARCHITECTURE.md");
        assertThat(packagesOf(module).map(place -> place.split("\\.")[0]))
                .as("the layers").contains("application", "port", "adapter");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modules")
    @DisplayName("divides its layers by topic only when it has more than one")
    void hasNoLonelyTopic(String module) {
        Pattern topic = Pattern.compile("(?:application\\.dto|application\\.service|port\\.in)\\.([a-z]+)");
        Set<String> topics = packagesOf(module).map(topic::matcher)
                .filter(Matcher::matches)
                .map(found -> found.group(1))
                .collect(toSet());

        assertThat(topics).as("the topics of the module").size().isNotEqualTo(1);
    }

    @ParameterizedTest(name = "*{0} in {1}")
    @CsvSource({
            "Controller,     adapter.in.web",
            "RepositoryJdbc, adapter.out.persistence",
            "Job,            adapter.in.schedule",
            "Jobs,           adapter.in.schedule",
            "UseCase,        'application.service port.in'",
            "DTO,            application.dto",
            "Mapper,         application.mapper",
            "Entity,         domain.entity",
            "Repository,     port.out"
    })
    @DisplayName("keeps each kind of class where the others have it: ")
    void keepsEachKindInItsPlace(String suffix, String places) {
        String[] allowed = Stream.of(places.split(" "))
                .map(place -> MODULES + "*." + place + "..")
                .toArray(String[]::new);

        classes().that().haveSimpleNameEndingWith(suffix).and().areTopLevelClasses()
                .should().resideInAnyPackage(allowed)
                .check(production);
    }

    @Test
    @DisplayName("is entered only through interfaces with the name of a use case")
    void isEnteredThroughUseCases() {
        classes().that().resideInAPackage(MODULES + "*.port.in..").and().areTopLevelClasses()
                .should().beInterfaces()
                .andShould().haveSimpleNameStartingWith("I")
                .andShould().haveSimpleNameEndingWith("UseCase")
                .check(production);
        classes().that().resideInAPackage(MODULES + "*.port.out..").and().areTopLevelClasses()
                .should().beInterfaces()
                .check(production);
    }

    @Test
    @DisplayName("keeps its services to itself: who is outside, and its own adapters, use the ports")
    void keepsItsServices() {
        noClasses().that().resideInAPackage(MODULES + "*.adapter..")
                .should().dependOnClassesThat().resideInAPackage(MODULES + "*.application.service..")
                .check(production);
        for (String module : modules()) {
            noClasses().that(describe("are not of " + module, type -> !moduleOf(type).equals(module)))
                    .should().dependOnClassesThat().resideInAPackage(MODULES + module + ".application.service..")
                    .check(production);
        }
    }
}
