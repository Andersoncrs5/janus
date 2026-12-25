package org.janus.shared.infrastructure.persistence;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.mockito.InjectSpy;
import io.restassured.specification.RequestSpecification;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.ApiInputs;
import org.janus.support.BaseTest;
import org.jboss.resteasy.reactive.RestPath;
import org.jboss.resteasy.reactive.RestQuery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mockingDetails;

/**
 * Looks at the statements themselves, because an answer without an error does not prove anything. Every endpoint is in
 * it, also the ones that do not exist yet.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("A text from outside that means something in SQL")
class UntrustedTextTest extends BaseTest {

    /**
     * Ends a text, a name, a statement and the rest of the line, and stands for any other text in a pattern.
     */
    private static final String TEXT = "o'zq\"%_\\; --";

    @InjectSpy
    JdbcExecutor database;

    /**
     * @param path      with the names of its parameters in braces
     * @param parameter takes a text
     */
    private record Question(String path, String parameter, boolean inPath) {

        @Override
        public String toString() {
            return path + (inPath ? " {" : " ?") + parameter;
        }
    }

    private static List<Question> questions() {
        return new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("org.janus").stream()
                .filter(type -> type.getSimpleName().endsWith("Controller"))
                .map(type -> (Class<?>) type.reflect())
                .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
                .filter(method -> method.isAnnotationPresent(GET.class))
                .flatMap(UntrustedTextTest::questionsOf)
                .distinct()
                .toList();
    }

    private static Stream<Question> questionsOf(Method method) {
        Path own = method.getAnnotation(Path.class);
        String path = ("/" + method.getDeclaringClass().getAnnotation(Path.class).value()
                + "/" + (own == null ? "" : own.value())).replaceAll("/+", "/").replaceAll("(?<=.)/$", "");
        return Arrays.stream(method.getParameters()).flatMap(parameter -> {
            if (ApiInputs.isFilter(parameter)) {
                return namesOf(parameter.getType()).map(name -> new Question(path, name, false));
            }
            if (parameter.getType() != String.class) {
                return Stream.empty();
            }
            return isInPath(parameter) ? Stream.of(new Question(path, parameter.getName(), true))
                    : isInQuery(parameter) ? Stream.of(new Question(path, parameter.getName(), false)) : Stream.empty();
        });
    }

    private static boolean isInPath(Parameter parameter) {
        return parameter.isAnnotationPresent(RestPath.class) || parameter.isAnnotationPresent(PathParam.class);
    }

    private static boolean isInQuery(Parameter parameter) {
        return parameter.isAnnotationPresent(RestQuery.class) || parameter.isAnnotationPresent(QueryParam.class);
    }

    private static Stream<String> namesOf(Class<?> filter) {
        return Stream.<Class<?>>iterate(filter, type -> type != Object.class, Class::getSuperclass)
                .flatMap(type -> Arrays.stream(type.getDeclaredFields()))
                .filter(field -> field.isAnnotationPresent(QueryParam.class))
                .map(field -> field.getAnnotation(QueryParam.class).value());
    }

    private List<SqlStatement> statements() {
        return mockingDetails(database).getInvocations().stream()
                .flatMap(call -> Arrays.stream(call.getArguments()))
                .flatMap(argument -> argument instanceof Collection<?> many ? many.stream() : Stream.of(argument))
                .filter(SqlStatement.class::isInstance)
                .map(SqlStatement.class::cast)
                .toList();
    }

    private void isNeverPartOfSql() {
        assertThat(statements()).extracting(SqlStatement::sql).noneMatch(sql -> sql.contains("zq"));
    }

    private static String askedFor(Question question) {
        return question.path().replaceAll("\\{(?!" + question.parameter() + "})[^}]+}", UUID.randomUUID().toString());
    }

    @TestFactory
    @DisplayName("is a value when somebody looks for it, in every endpoint")
    Stream<DynamicTest> looksFor() {
        String token = loginMasterHTTP().token();
        assertThat(questions()).hasSizeGreaterThan(80);
        return questions().stream().map(question -> dynamicTest(question.toString(), () -> {
            clearInvocations(database);
            RequestSpecification request = as(token).redirects().follow(false);
            if (question.inPath()) {
                // Nothing of Janus sees a path with a backslash
                request.pathParam(question.parameter(), TEXT.replace("\\", ""));
            } else {
                request.queryParam(question.parameter(), TEXT);
            }

            assertThat(request.get(askedFor(question)).statusCode()).isLessThan(500);
            isNeverPartOfSql();
        }));
    }

    static Stream<Map.Entry<String, Map<String, String>>> records() {
        String slug = "zq-" + UUID.randomUUID();
        return Stream.of(
                Map.entry("/v1/role", Map.of("name", TEXT, "slug", slug, "description", TEXT)),
                Map.entry("/v1/permission", Map.of("name", TEXT, "slug", slug, "description", TEXT,
                        "module", "zq", "resource", "zq", "action", "zq")));
    }

    @Nested
    @DisplayName("is only a text")
    class OnlyText {

        @ParameterizedTest
        @MethodSource("org.janus.shared.infrastructure.persistence.UntrustedTextTest#records")
        @DisplayName("that comes back as it was: ")
        void writes(Map.Entry<String, Map<String, String>> record) {
            clearInvocations(database);

            String id = as(loginMasterHTTP()).body(record.getValue())
                    .post(record.getKey())
                    .then().statusCode(201).extract().path("data.id");

            as(loginMasterHTTP()).get(record.getKey() + "/" + id)
                    .then().statusCode(200)
                    .body("data.name", equalTo(TEXT))
                    .body("data.description", equalTo(TEXT));
            isNeverPartOfSql();
            assertThat(statements()).filteredOn(statement -> statement.sql().startsWith("INSERT"))
                    .flatExtracting(SqlStatement::parameters).contains(TEXT);
        }

        @ParameterizedTest
        @ValueSource(strings = {"___", "%%%", "\\\\\\"})
        @DisplayName("whose signs do not stand for anything else when somebody looks for it: ")
        void patterns(String signs) {
            createRoleHTTTP(loginMasterHTTP());

            as(loginMasterHTTP()).queryParam("name", signs).queryParam("name_match", "CONTAINS")
                    .get("/v1/role")
                    .then().statusCode(200).body("content", empty());
        }
    }
}
