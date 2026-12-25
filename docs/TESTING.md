# Testing

More than 4000 tests check Janus: most of them alone and in milliseconds, the others against a real PostgreSQL, Kafka
and Redis. They are also the best description of what Janus does, because each of them says it in a sentence.

## Run them

You need a JDK 25 and, for everything but the unit tests, Docker. Quarkus starts what the tests need, in containers of
its own, and takes it away again.

```bash
./mvnw test                                      # everything
./mvnw test -Dgroups=unit                        # only what needs nothing but Java
./mvnw test -Dgroups=concurrency                 # what depends on who comes first
./mvnw test -Dtest=CreateUserUseCaseTest         # one class
./mvnw test -Dtest='CreateUser*#*duplicate*'     # some methods
./mvnw quarkus:test                              # again after each change, only what the change can break
```

| Tag            | Tests                                                                                                         |
|----------------|---------------------------------------------------------------------------------------------------------------|
| `unit`         | One class with nothing real around it. No Docker                                                              |
| `integration`  | The application as a whole, from the HTTP request to the row in the database (`@QuarkusTest`)                 |
| `architecture` | What the code and the guides have to be like: who may call whom, that each setting has its line in a guide, … |
| `contract`     | What other systems rely on: the description of the API and the events                                         |
| `concurrency`  | Many at the same time. They run some times in a row, because once proves little                               |

To run them on several machines, as the workflow does: `./mvnw test -Dtest="$(tools/test-parts.py 1/4)"`.

To use a PostgreSQL of your own, **which the tests change**, set `QUARKUS_DATASOURCE_JDBC_URL`,
`QUARKUS_DATASOURCE_USERNAME` and `QUARKUS_DATASOURCE_PASSWORD`.

## How good are they?

```bash
./mvnw verify -Pcoverage                         # target/site/jacoco/index.html. Too little breaks the build
tools/openapi.sh target/openapi                  # the descriptions of the API and the events
npm ci --prefix tools/contracts && npm --prefix tools/contracts run check
```

The tests of the API compare each answer with its description. An answer, a field or a status that the description does
not have fails the test that got it, so the description cannot be wrong.

## Write one

First the test, then the code. It has to fail for the right reason before it passes.

```java
@Tag("unit")
@DisplayName("RenewKeyUseCase")
@ExtendWith(MockitoExtension.class)
class RenewKeyUseCaseTest {

    @Mock
    KeyRepository keys;

    @Captor
    ArgumentCaptor<KeyEntity> saved;

    @Nested
    @DisplayName("refuses")
    class Refuses {

        @ParameterizedTest
        @EnumSource(value = KeyStatus.class, names = "ACTIVE", mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("a key that is ")
        void others(KeyStatus status) {
            …
            assertThat(result).returns(409, Result::getStatus);
            verify(keys, never()).save(any());
        }
    }
}
```

| Rule                                                                                                                | Why                                                      |
|---------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------|
| Every class, group and test has a `@DisplayName` that says what happens, from outside                               | The report reads like a specification                    |
| Every class is `unit` or `integration`                                                                              | Nobody waits for Docker to check a calculation           |
| A dozen tests in one class need `@Nested` groups                                                                    | So does whoever looks for one of them                    |
| The same test with other values is a `@ParameterizedTest` (`@EnumSource`, `@CsvSource`, `@MethodSource` with names) | A loop stops at the first problem and does not say which |
| What depends on timing is a `@RepeatedTest` with the tag `concurrency`                                              |                                                          |
| AssertJ checks, and nothing else does                                                                               | One language, and messages that help                     |
| Nobody sleeps. Awaitility waits until something is there                                                            | A time that somebody guessed is too long or too short    |
| `verify`, an `ArgumentCaptor` and `InOrder` say what a use case did, `verifyNoMoreInteractions` what it did not     |                                                          |
| Each test makes its own users and roles, with names by chance                                                       | They run in any order, and at the same time              |
| Time comes from the `TestClock`                                                                                     |                                                          |

Most of them are rules that a test checks (`TestConventionsTest`). [BaseTest](../src/test/java/org/janus/support/BaseTest.java)
creates users, operators with some permissions, roles and applications, and reads the e-mails that Janus sent.

### Tests that look at everything

Some rules are about classes that do not exist yet. Tests find these classes and fail when one breaks the rule, so
nobody has to remember it:

| Test                                               | What it asks for                                                                                                     |
|----------------------------------------------------|----------------------------------------------------------------------------------------------------------------------|
| `ArchitectureTest`                                 | The modules and layers use only what they may. Every change locks its row first                                      |
| `ModuleLayoutTest`                                 | Every module has [the same layout](ARCHITECTURE.md#5-internal-module-organization), and nobody goes around its ports |
| `EndpointAccessTest`                               | Every endpoint says who may use it                                                                                   |
| `EveryInputTest`, `InputFitsTheDatabaseTest`       | [Everything that comes from outside](VALIDATION.md) has a limit                                                      |
| `FiltersTest`, `EnumsInDatabaseTest`               | All lists have the same [filters](LISTS.md), and the enums are the ones of the database                              |
| `ApiDescriptionTest`, `AsyncApiTest`, `EventsTest` | Every field and every event has a description                                                                        |
| `TellAuditStoriesUseCaseTest`                      | Every event tells its story in the [audit log](AUDIT.md)                                                             |
| `SettingsTest`, `GuideLinksTest`, `*GuideTest`     | The guides have every setting, metric and template, and no link that leads nowhere                                   |

Two more look over the shoulder of every integration test, without being asked: `ApiContract` compares each answer of the
API with its description, and `EventContract` each event with its JSON Schema in
[asyncapi.yaml](../src/main/resources/META-INF/asyncapi.yaml). A field that nobody described makes the test fail that
caused it.

## Tests in the Browser

The tests in `e2e` open the pages of Janus in Chromium, on a computer and on a phone. An application that knows nothing
about Janus, only a library for OpenID Connect, logs its users in there. They also check that everybody can use the
pages ([axe](https://github.com/dequelabs/axe-core)), and fail when the browser complains about anything.

They need Docker and Node.js 22 or newer. Start Janus, as its image has it, and then the tests:

```bash
docker compose -f compose.yaml -f e2e/compose.yaml up --build --detach --wait
cd e2e
npm ci
npx playwright install chromium
npm test
```

[e2e/compose.yaml](../e2e/compose.yaml) lets people also log in with the accounts of a company that does not exist, which
these tests bring along. It uses the network of the machine: on a Mac or on Windows, turn on *Enable host networking* in
the settings of Docker Desktop. To run them against `./mvnw quarkus:dev`, copy the variables `JANUS_SOCIAL_OIDC_ACME_*`
from there.

| Variable                                      | What it is                                       | Default                       |
|-----------------------------------------------|--------------------------------------------------|-------------------------------|
| `JANUS_URL`                                   | Where Janus is, the same address as its `issuer` | `http://localhost:8080`       |
| `JANUS_MASTER_EMAIL`, `JANUS_MASTER_PASSWORD` | An operator who registers applications           | The ones of the profile `dev` |
