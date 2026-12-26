# Contributing

Thank you for looking at this. A question, an idea or a report of something that does not work helps as much as code.

**You found a way to break in?** Tell it
[only to the people of the project](https://github.com/Andersoncrs5/janus/security/advisories/new), and not in an issue.

## Before you write code

Open [an issue](https://github.com/Andersoncrs5/janus/issues/new/choose) for anything that is more than a correction.
Then nobody works for a week on what somebody else is doing, or on what does not fit. The [roadmap](api/docs/ROADMAP.md)
has ideas, and the [decisions](api/docs/decisions/README.md) say why some things are not as you may expect.

## Set it up

You need a JDK 25 and Docker, and nothing else.

```bash
git clone https://github.com/Andersoncrs5/janus.git
cd janus
docker compose --file ops/docker/compose.yaml up --detach postgres
export QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5432/janus \
  QUARKUS_DATASOURCE_USERNAME=janus QUARKUS_DATASOURCE_PASSWORD=janus
cd api
./mvnw quarkus:dev
```

Janus starts again by itself when you save a file. Log in at <http://localhost:8080/account> as `admin@janus.local` with
`MasterPassword123!`, and read the API at <http://localhost:8080/docs>.

## Where things go

[Architecture](api/docs/ARCHITECTURE.md) has a map. In short: a new thing that the API does is

1. a test that fails,
2. a port in `port.in` and a use case in `application.service`, which returns a `Result`,
3. what it needs from outside, in `port.out`, and the adapter that has it,
4. an endpoint in `adapter.in.web`, with `@RequiresPermission`, all its answers, and rules for every field,
5. the permission in `application.yaml`, when it is a new one,
6. an event, when other systems should hear about it, with its description in `asyncapi.yaml` and a sentence for the
   audit log.

You do not have to remember that. When something is missing, a test says what and where.

## What the code is like

- English, in names, comments, messages and tests.
- Names say what something is for. A comment says **why**, when the code cannot.
- No layer that only passes a call on, and no interface with a single user "for later".
- `@ResultTransaction` and never `@Transactional`. Lock a row before you change it
  ([why](api/docs/decisions/010-lock-before-change.md)).
- A text that somebody sent has a limit, and goes to the log through `Texts.forLog`.
- What another system answers may be slow, wrong or missing: use a [guard](api/docs/RESILIENCE.md).
- Nothing secret in the repository, also not for tests.

## Before you push

In the folder `api`:

```bash
./mvnw spotless:apply                       # formats the code
./mvnw test                                 # all tests. -Dgroups=unit for the quick ones
./mvnw verify -Pquality -DskipTests         # Checkstyle, PMD, SpotBugs, Find Security Bugs
../ops/cicd/lint.sh                         # workflows, scripts, Dockerfiles, guides, alerts, secrets
```

The workflow does the same and more, and *Good to merge* turns green when all of it is fine. These are for when you
changed something that they look at:

| Command                                             | When                                                                                         |
|-----------------------------------------------------|----------------------------------------------------------------------------------------------|
| `./mvnw verify -Pcoverage`                          | You want to see which lines no test runs                                                     |
| `./mvnw test-compile -Pmutation`                    | You changed rules in a `domain`                                                              |
| `ops/cicd/api-changes.sh master`                    | You changed the API, and want to know what breaks for others                                 |
| `ops/cicd/dependency-check.sh`, `ops/cicd/trivy.sh` | You added a library, or changed the image                                                    |
| `ops/cicd/load.sh`, `ops/cicd/zap.sh`               | You changed what happens in every request ([how](api/docs/TESTING.md#what-a-real-one-does))  |
| `ops/cicd/kubernetes.sh`                            | You changed `ops/k8s`, or how Janus starts and stops ([how](ops/k8s/README.md#try-a-change)) |
| `cd e2e && npm test`                                | You changed a page ([how](api/docs/TESTING.md#tests-in-the-browser))                         |

[Testing](api/docs/TESTING.md) says how to write a test that fits.

## Tables

Until there is a release, change `api/src/main/resources/db/migrations/V1__janus.sql`, and throw your own database away
(`docker compose down --volumes` in `ops/docker`). [After it](api/docs/decisions/008-one-migration-file.md), every
change is a new file.

## Commits

One commit does one thing, works without the next one, and has its tests and its guide in it. The first line says what
is different now, as in [Conventional Commits](https://www.conventionalcommits.org):

```text
fix(web): say that a character is impossible, and not that a rule of the database was broken

A NUL character in a parameter went to PostgreSQL, which refuses it. The answer said that a value was too long, and the
log had a stack trace that anybody could cause as often as they liked.
```

`feat`, `fix`, `refactor`, `perf`, `test`, `docs`, `build`, `ci` or `chore`, with the module in parentheses. The text
below says why, when the first line is not enough. Changes of the API that break something have a `!` after the
parentheses, and a line in [Upgrading](api/docs/UPGRADING.md).

## Pull requests

Small ones are read the same day, and large ones when somebody finds the time. The template asks for what a reviewer
wants to know. What you send is under the [license](LICENSE) of the project.
