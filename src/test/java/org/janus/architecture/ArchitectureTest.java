package org.janus.architecture;

import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.core.domain.properties.CanBeAnnotated.Predicates.annotatedWith;
import static com.tngtech.archunit.lang.conditions.ArchConditions.be;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.codeUnits;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static java.util.stream.Collectors.toSet;

/**
 * Keeps the module graph and the hexagonal layers described in docs/ARCHITECTURE.md true.
 */
@Tag("unit")
@Tag("architecture")
@DisplayName("Architecture")
class ArchitectureTest {

    private static JavaClasses production;

    @BeforeAll
    static void importClasses() {
        production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.janus");
    }

    @Nested
    @DisplayName("Modules")
    class Modules {

        @Test
        @DisplayName("have no cycles between them")
        void haveNoCycles() {
            slices().matching("org.janus.modules.(*)..")
                    .should().beFreeOfCycles()
                    .check(production);
        }

        @ParameterizedTest(name = "{0} may only depend on: {1}")
        @CsvSource(delimiter = '|', nullValues = "nothing", value = {
                "identity       | notification",
                "authorization  | identity.domain.event",
                "reliability    | nothing",
                "notification   | reliability",
                "keys           | nothing",
                "mfa            | identity",
                "passkey        | identity",
                "social         | identity",
                "apikey         | identity authorization",
                "authentication | identity authorization keys mfa passkey social",
                "oauth          | identity authorization authentication keys sso",
                "sso            | identity authentication mfa passkey social",
                "alert          | identity mfa passkey apikey authentication authorization notification reliability social",
                "audit          | nothing",
                "activity       | nothing",
                "job            | nothing",
                "retention      | nothing",
                "access         | identity authorization oauth",
        })
        @DisplayName("depend only on the modules that they may depend on: ")
        void onlyDependOnAllowedModules(String module, String allowed) {
            Stream<String> others = allowed == null ? Stream.empty() : Arrays.stream(allowed.split(" "));
            String[] permitted = Stream.concat(Stream.of(module), others)
                    .map(name -> "org.janus.modules." + name + "..")
                    .toArray(String[]::new);

            classes().that().resideInAPackage("org.janus.modules." + module + "..")
                    .should().onlyDependOnClassesThat(
                            resideOutsideOfPackage("org.janus.modules..")
                                    .or(resideInAnyPackage(permitted)))
                    .check(production);
        }

        @Test
        @DisplayName("are never used by the shared kernel")
        void areNeverUsedByTheSharedKernel() {
            noClasses().that().resideInAPackage("org.janus.shared..")
                    .should().dependOnClassesThat().resideInAPackage("org.janus.modules..")
                    .check(production);
        }

        @Test
        @DisplayName("do not reach into the adapters of another module")
        void doNotReachIntoForeignAdapters() {
            for (String module : new String[]{"identity", "authorization", "authentication", "reliability", "keys",
                    "mfa", "passkey", "social", "apikey", "oauth", "sso", "notification", "alert", "audit", "activity",
                    "access", "job", "retention", "bootstrap"}) {
                noClasses().that().resideOutsideOfPackage("org.janus.modules." + module + "..")
                        .should().dependOnClassesThat()
                        .resideInAPackage("org.janus.modules." + module + ".adapter..")
                        .check(production);
            }
        }
    }

    @Nested
    @DisplayName("Layers")
    class Layers {

        @Test
        @DisplayName("domain does not know the application, the ports or the adapters")
        void domainIsIndependent() {
            noClasses().that().resideInAPackage("org.janus.modules.*.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.janus.modules.*.application..",
                            "org.janus.modules.*.port..",
                            "org.janus.modules.*.adapter..")
                    .check(production);
        }

        @Test
        @DisplayName("application does not know the adapters")
        void applicationDoesNotKnowAdapters() {
            noClasses().that().resideInAnyPackage("org.janus.modules.*.application..", "org.janus.modules.*.port..")
                    .should().dependOnClassesThat().resideInAPackage("org.janus.modules.*.adapter..")
                    .check(production);
        }

        @Test
        @DisplayName("web adapters talk to use cases, not to repositories")
        void webDoesNotUseRepositories() {
            noClasses().that().resideInAPackage("org.janus.modules.*.adapter.in..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.janus.modules.*.port.out..",
                            "org.janus.modules.*.adapter.out..")
                    .check(production);
        }

        @Test
        @DisplayName("only persistence code uses JDBC")
        void onlyPersistenceUsesJdbc() {
            noClasses().that().resideOutsideOfPackages(
                            "org.janus.modules.*.adapter.out.persistence..",
                            "org.janus.shared.infrastructure.persistence..")
                    .should().dependOnClassesThat().resideInAnyPackage("java.sql..", "javax.sql..", "org.postgresql..")
                    .check(production);
        }
    }

    @Nested
    @DisplayName("Other systems")
    class OtherSystems {

        /**
         * The guards of docs/RESILIENCE.md only help when nobody goes around them.
         */
        @ParameterizedTest(name = "{0} only behind the guards of {1}")
        @CsvSource({
                "java.net.http.HttpClient, OutboundHttp",
                "java.net.HttpURLConnection, nobody",
                "java.net.Socket, nobody",
                "io.quarkus.mailer.reactive.ReactiveMailer, SmtpEmailSender",
                "io.quarkus.mailer.Mailer, nobody",
                "io.smallrye.reactive.messaging.MutinyEmitter, KafkaEventPublisher",
                "org.eclipse.microprofile.reactive.messaging.Emitter, nobody",
                "javax.sql.DataSource, JdbcExecutor",
                "io.agroal.api.AgroalDataSource, DatabaseRetries",
        })
        @DisplayName("are only asked where a timeout, a retry and a pause wait for them: ")
        void guarded(String client, String guardian) {
            noClasses().that().doNotHaveSimpleName(guardian)
                    .should().dependOnClassesThat().haveFullyQualifiedName(client)
                    .check(production);
        }

        @Test
        @DisplayName("are Redis only for the limits of requests")
        void redis() {
            noClasses().that().resideOutsideOfPackage("org.janus.shared.infrastructure.limits..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("io.quarkus.redis..", "io.vertx.mutiny.redis..", "io.vertx.redis..")
                    .check(production);
        }
    }

    @Nested
    @DisplayName("Changes in the database")
    class Changes {

        private static final Set<String> CHANGES = Set.of("save", "deleteById");

        @Test
        @DisplayName("are transactions that end with the Result, and start again when the database gives them up")
        void endWithTheResult() {
            methods().that().areAnnotatedWith(Transactional.class)
                    .should(be(annotatedWith(describe("a TxType of its own", (JavaAnnotation<?> annotation) ->
                            annotation.as(Transactional.class).value() != Transactional.TxType.REQUIRED))))
                    .because("@ResultTransaction does the same, and more")
                    .check(production);
        }

        @Test
        @DisplayName("begin with SELECT ... FOR UPDATE, so that nobody else changes the row in between")
        void beginWithTheLock() {
            codeUnits().that().areDeclaredInClassesThat().resideInAPackage("org.janus.modules..")
                    .and(describe("change a row", unit -> calls(unit, CHANGES::contains)))
                    .should(ArchCondition.from(describe("lock it before", Changes::locks)))
                    .check(production);
        }

        /**
         * The lock may be in the method itself, in one of its class that it calls, or in all those that call it.
         */
        private static boolean locks(JavaCodeUnit unit) {
            Predicate<JavaCodeUnit> itself = found -> calls(found, name -> name.endsWith("ForUpdate"));
            Set<JavaCodeUnit> callers = unit.getAccessesToSelf().stream()
                    .map(JavaAccess::getOrigin)
                    .filter(caller -> !caller.equals(unit))
                    .collect(toSet());
            return itself.test(unit)
                    || unit.getCallsFromSelf().stream()
                            .filter(call -> call.getTargetOwner().equals(unit.getOwner()))
                            .flatMap(call -> call.getTarget().resolveMember().stream())
                            .anyMatch(member -> member instanceof JavaCodeUnit own && itself.test(own))
                    || !callers.isEmpty() && callers.stream().allMatch(Changes::locks);
        }

        private static boolean calls(JavaCodeUnit unit, Predicate<String> name) {
            return Stream.concat(unit.getAccessesFromSelf().stream(), unit.getMethodReferencesFromSelf().stream())
                    .anyMatch(access -> access.getTargetOwner().getPackageName().contains(".port.out")
                            && name.test(access.getTarget().getName()));
        }
    }

    @Nested
    @DisplayName("Conventions")
    class Conventions {

        @Test
        @DisplayName("use cases and their ports live in the expected packages")
        void useCasesLiveInTheirPackage() {
            classes().that().haveSimpleNameEndingWith("UseCase")
                    .and().areNotInterfaces()
                    .and().doNotHaveModifier(JavaModifier.ABSTRACT)
                    .should().resideInAPackage("org.janus.modules.*.application.service..")
                    .check(production);
            classes().that().areInterfaces().and().haveSimpleNameEndingWith("UseCase")
                    .should().haveSimpleNameStartingWith("I")
                    .andShould().resideInAPackage("org.janus.modules.*.port.in..")
                    .check(production);
        }

        @Test
        @DisplayName("controllers and repositories live in their adapter package")
        void adaptersLiveInTheirPackage() {
            classes().that().haveSimpleNameEndingWith("Controller")
                    .should().resideInAnyPackage(
                            "org.janus.modules.*.adapter.in.web..", "org.janus.shared.infrastructure.openapi")
                    .check(production);
            classes().that().haveSimpleNameEndingWith("RepositoryJdbc")
                    .should().resideInAPackage("org.janus.modules.*.adapter.out.persistence..")
                    .check(production);
        }

        @Test
        @DisplayName("nothing writes to the standard streams")
        void nothingWritesToStandardStreams() {
            NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS.check(production);
        }
    }
}
