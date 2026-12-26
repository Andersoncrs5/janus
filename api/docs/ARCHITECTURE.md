# Architecture

Janus is one application: a **modular monolith** with hexagonal modules. One is enough to run it, and many share the
work, because everything that has to stay is in PostgreSQL.

Why it is like this, and what the other ways would have cost, is in the [decisions](decisions/README.md).

## What is around it

```mermaid
flowchart LR
    People([People]) -->|pages and passkeys| Janus
    Apps[Applications] -->|OpenID Connect, REST| Janus
    Gateways[Gateways and APIs] -->|check a token or a permission| Janus
    HR[Entra ID, Okta, human resources] -->|SCIM| Janus
    Janus -->|everything that stays| PostgreSQL[(PostgreSQL)]
    Janus -.->|events, notifications| Kafka{{Kafka}}
    Kafka -.->|commands| Janus
    Janus -.->|limits of requests| Redis[(Redis)]
    Janus -.->|e-mails| Mail[Mail server]
    Janus -.->|login with other accounts| Providers[Google, GitHub, …]
    Janus -.->|traces, metrics, logs| Collector[OpenTelemetry, Prometheus]
```

Only PostgreSQL has to be there. Everything with a broken line is off until a setting turns it on, or can be gone for a
while: Janus [goes on without it](RESILIENCE.md) and makes up for it later.

| Port | For whom                                                                                               |
|------|--------------------------------------------------------------------------------------------------------|
| 8080 | Everybody: the API, the pages and the endpoints of OpenID Connect                                      |
| 9000 | Operators only: health and metrics. The proxy in front of Janus must not let anybody else through here |

## The modules

| Module           | What it looks after                                                                                           |
|------------------|---------------------------------------------------------------------------------------------------------------|
| `identity`       | Users, their passwords and e-mail addresses, and [what Janus knows about them](PERSONAL_DATA.md)              |
| `authorization`  | Roles, permissions, groups, and who has which                                                                 |
| `authentication` | Logins, sessions, refresh tokens, limits for who guesses, and [operators who act as a user](IMPERSONATION.md) |
| `mfa`            | Second factors and recovery codes                                                                             |
| `passkey`        | [Passkeys](PASSKEYS.md)                                                                                       |
| `social`         | [Logins with accounts of other systems](SOCIAL_LOGIN.md)                                                      |
| `device`         | [What people log in with](DEVICES.md), and which of it they trust                                             |
| `keys`           | The keys that sign the tokens                                                                                 |
| `sso`            | The pages, and the login that all applications share                                                          |
| `oauth`          | Janus as a provider of [OAuth 2.0 and OpenID Connect](OAUTH.md)                                               |
| `apikey`         | [Keys for programs](API_KEYS.md)                                                                              |
| `scim`           | [Users and groups that another system looks after](SCIM.md)                                                   |
| `access`         | [Answers for gateways and other APIs](ACCESS.md): who is this, and what may they do?                          |
| `reliability`    | Outbox, [events](EVENTS.md), inbox, [commands](COMMANDS.md), [dead letters](DEAD_LETTERS.md), idempotency     |
| `notification`   | [Messages for people](NOTIFICATIONS.md), as an e-mail or for a system that sends them                         |
| `alert`          | What people hear about when it happens to their account, such as an unusual login                             |
| `audit`          | [Who changed what](AUDIT.md), in a chain that shows when somebody changes it                                  |
| `activity`       | [Who asked for what](AUDIT.md#every-request)                                                                  |
| `job`            | [What runs by the clock](JOBS.md), once for all instances, with a history                                     |
| `retention`      | [How long the history stays](RETENTION.md)                                                                    |
| `bootstrap`      | The first roles, the first permissions and the first operator                                                 |

They may only use each other in this direction, and never in a circle. A module that does not need to know who listens
publishes an event instead:

```mermaid
flowchart TD
    oauth --> sso
    sso --> authentication
    authentication --> mfa & passkey & social & device & keys
    device --> mfa
    apikey --> authorization
    scim --> authorization
    access --> oauth
    authentication --> authorization
    mfa & passkey & social --> identity
    authorization -.->|only its events| identity
    identity --> notification
    notification --> reliability
```

`alert` and `bootstrap` know most of the others, and `audit`, `activity`, `job` and `retention` know nobody. The table
with every line is in `ArchitectureTest`, which fails when the code does something else.

What all of them need is in `org.janus.shared`: `domain` has the words that have no owner (`Result`, `Page`, the
filters, the rules for texts), and `infrastructure` the ones that need a framework (SQL, HTTP, security, metrics,
retries). It never uses a module.

## How a module looks

Every module has the same layout, so who knows one knows them all. A module has only the places that it needs: there
are no empty layers, and no class that only passes a call on.

| Place                     | What is there                                                                     | Names                               |
|---------------------------|-----------------------------------------------------------------------------------|-------------------------------------|
| `domain`                  | The rules and the values that need nothing from outside                           | Words of the subject                |
| `domain.entity`           | What the database keeps                                                           | `…Entity`                           |
| `domain.event`            | What happened, for the other modules, the audit log and Kafka                     | A past tense, such as `UserCreated` |
| `port.in`                 | What the module does for the others. The only way in                              | `I…UseCase`                         |
| `port.out`                | What the module needs from outside                                                | `…Repository`, or what it does      |
| `application.service`     | The use cases and what they share. Nobody outside sees them                       | `…UseCase` for what a port calls    |
| `application.dto`         | What goes in and out of the API                                                   | `…DTO`                              |
| `application.mapper`      | From an entity to a DTO, when MapStruct does it                                   | `…Mapper`                           |
| `adapter.in.web`          | The endpoints and the pages                                                       | `…Controller`                       |
| `adapter.in.event`        | Listens to the events of the other modules                                        | `…Events`                           |
| `adapter.in.schedule`     | The [jobs](JOBS.md)                                                               | `…Job`                              |
| `adapter.in.messaging`    | The [commands](COMMANDS.md) from Kafka                                            | `…Commands`                         |
| `adapter.in.security`     | Tells who is calling                                                              | `…IdentityProvider`                 |
| `adapter.out.persistence` | The SQL                                                                           | `…RepositoryJdbc`                   |
| `adapter.out.*`           | One place for each other system: `http`, `login`, `mail`, `messaging`, `provider` | What it does                        |

A module that looks after several things divides `dto`, `service` and `port.in` by topic, such as
`authentication.port.in.session`. One with a single topic does not.

The dependencies point to the middle:

```mermaid
flowchart TD
    AdapterIn[adapter.in] --> PortIn[port.in]
    Service[application.service] -. implements .-> PortIn
    Service --> Domain[domain]
    Service --> PortOut[port.out]
    AdapterOut[adapter.out] -. implements .-> PortOut
    AdapterOut --> Outside[(PostgreSQL, Kafka, mail server, …)]
```

`ModuleLayoutTest` fails for a class in another place, for a name that says something else, and for who goes around a
port. `ArchitectureTest` has the table of which module may depend on which.

## What happens to a request

```mermaid
sequenceDiagram
    participant C as Client
    participant F as Filters
    participant R as Controller
    participant U as Use case
    participant D as PostgreSQL
    C ->> F: POST /v1/role
    F ->> F: Too many requests? → 429
    F ->> D: Who is it, and what may they do now?
    F ->> F: Not enough → 401 or 403
    F ->> D: The same Idempotency-Key again? → the first answer
    F ->> R: Every field fits? If not → 400
    R ->> U: execute(…)
    U ->> D: BEGIN, SELECT … FOR UPDATE, change
    U ->> D: The audit log and the outbox, in the same transaction
    U ->> D: COMMIT
    U -->> R: Result
    R -->> C: 201, or problem+json with the reason
    F ->> D: One line in the log of requests
```

- **Who may do what** is not in the token. Janus reads the roles and the permissions again for each request, so what
  somebody loses is gone at once. A controller says what it asks for with `@RequiresPermission`, and a test fails for an
  endpoint that says nothing.
- **A use case returns a `Result`**, also when it says no: a refusal is an answer, and not an exception. What went wrong
  has a status and a `code` that programs understand.
- **A transaction ends with its `Result`**: `@ResultTransaction` commits what worked, rolls back what did not, and
  starts again when the database gave it up because of another one.
- **Whoever changes a row has it first**, with `SELECT … FOR UPDATE`, and counts its `version` up. A client that sends
  an old `version` gets a 409 and overwrites nothing.

## How the modules talk

A use case that changed something fires an event, such as `UserDeactivated`. The others listen **in the same
transaction**: the sessions of the user end, the audit log writes it down, and the outbox keeps it for Kafka. Either all
of that happens or nothing does.

```mermaid
flowchart LR
    U[Use case] -->|fires| E((UserDeactivated))
    E --> S[authentication: ends the sessions]
    E --> A[audit: writes it down]
    E --> O[(outbox)]
    O -->|a job, some moments later| K{{Kafka: janus.user}}
    K --> X[Other systems]
    Y[Other systems] --> C{{Kafka: janus.commands}}
    C --> I[(inbox: once each)]
    I --> U2[The same use cases as the API]
    I -->|did not work| T{{Kafka: retry topics}} --> C2[Again, later]
    T -->|never worked| DL[(dead letters)]
```

The outbox means that Kafka may be gone for a day: the events wait in the database and leave in their order. The inbox
means that a message that comes twice only works once.

## A login

```mermaid
sequenceDiagram
    participant C as Client
    participant R as AuthController
    participant L as LoginUseCase
    participant T as Throttle
    participant I as Identity
    participant S as OpenSessionUseCase
    participant Z as Authorization
    participant K as Keys
    C ->> R: POST /v1/auth/login
    R ->> L: e-mail, password, address, user agent
    L ->> T: Count the attempt for the address and the account
    alt too many mistakes
        T -->> L: How long to wait
        L -->> C: 429 with Retry-After
    end
    L ->> I: Find the user and verify the password
    alt wrong password or no such user
        L -->> C: 401, the same answer in the same time
    end
    L ->> T: Forget the mistakes of the account
    L ->> S: Open a session
    S ->> Z: Roles and permissions of the user
    S ->> K: Sign the access token
    S -->> L: Access token and refresh token
    L -->> R: Result
    R -->> C: 200
```

The login is not one transaction, because a refused one must not undo what it counted and recorded. Whatever comes out,
there is a record of it.

A session is what a login gives. Access tokens live for some minutes, name their session and stop with it. A refresh
token works once. One that comes back after it was used is in somebody else's hands, so it ends the session.

The roles and permissions in the token are for services that check it on their own, with the keys of
`/.well-known/jwks.json`. They are as old as the token.

## The database

- The SQL is in the repositories, for everybody to read. There is no object-relational mapper.
- Flyway makes the tables when Janus starts. `src/main/resources/db/migrations/V1__janus.sql` has all of them, until
  there is a release. After that, [a change is a new file](../../ops/docs/RELEASES.md#make-one).
- The rules that must always be true are in the database, too: unique names, foreign keys, and the values that a column
  may have. Two requests at the same moment cannot break them.
- The identifiers are UUIDs by chance, so that nobody can guess another one, or how many there are.
- Passwords, tokens, codes and keys are only there as hashes. What Janus has to read again is encrypted
  ([Security](SECURITY.md)).

## More than one

Start as many as you need, with the same settings. They need no session that sticks to one of them.

| What                              | How they share it                                                                           |
|-----------------------------------|---------------------------------------------------------------------------------------------|
| Sessions, codes, limits of logins | In PostgreSQL                                                                               |
| Limits of requests                | In Redis. Without it, [each one counts on its own](RESILIENCE.md)                           |
| Jobs                              | The first one that takes the row of the job in the database runs it                         |
| Events of the outbox              | One at a time sends them, so that they keep their order                                     |
| Commands from Kafka               | The consumer group divides the partitions. What one had when it went away, another one does |
| Keys that sign the tokens         | In PostgreSQL, encrypted. Each one looks again when it meets a key that it does not know    |

## Where to look

| What                              | Where                                                                                                                                                                |
|-----------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Settings, with a comment for each | [application.yaml](../src/main/resources/application.yaml), [Configuration](CONFIGURATION.md)                                                                        |
| Tables                            | [V1__janus.sql](../src/main/resources/db/migrations/V1__janus.sql)                                                                                                   |
| Description of the API            | `/docs`, `/q/openapi`                                                                                                                                                |
| Description of the events         | [asyncapi.yaml](../src/main/resources/META-INF/asyncapi.yaml)                                                                                                        |
| Rules of the architecture         | [ArchitectureTest](../src/test/java/org/janus/architecture/ArchitectureTest.java), [ModuleLayoutTest](../src/test/java/org/janus/architecture/ModuleLayoutTest.java) |
| What the code has to be like      | [Contributing](../../CONTRIBUTING.md), [Testing](TESTING.md)                                                                                                         |
