# Janus — Identity and Access Management API

Janus is a backend API focused on **identity, authentication, and authorization**. It provides user and credential
management, role-based access control (RBAC), JWT-based authentication, and supporting mechanisms for safer request
processing and operational reliability.

The project is built with Java and Quarkus and follows a modular, ports-and-adapters (hexagonal) organization,
separating web adapters, application use cases, domain entities, and persistence adapters.

## Features

- **Identity and authentication** — registration, login with a password or a passkey, second factor, access tokens
  signed with rotating RSA keys, and Argon2id password hashing.
- **Authorization and access control** — roles, permissions, user-role assignments, role-permission assignments, and
  permission checks at the application boundary.
- **Token and login security** — refresh-token revocation/deletion, session and refresh-token domain services, and
  login-attempt tracking.
- **API keys** — programs that work for an operator without a password, with the permissions, the networks and the time
  that the operator chose ([guide](docs/API_KEYS.md)).
- **Login for other applications** — an OAuth 2.0 and OpenID Connect provider with its own login pages: single sign-on,
  consent, refresh tokens, tokens for systems, and logout everywhere ([guide](docs/OAUTH.md)).
- **Login with other accounts** — Google, Microsoft, Apple, Facebook, GitHub, GitLab, LinkedIn, Discord, X and any other
  OpenID provider, each one on when its settings are there ([guide](docs/SOCIAL_LOGIN.md)).
- **Users of other systems** — the system of the human resources, Microsoft Entra ID or Okta creates the users, puts
  them in groups and ends their access on the last day, with SCIM 2.0 ([guide](docs/SCIM.md)).
- **Notifications** — confirmation of addresses, forgotten passwords, invitations and security notices. Janus sends the
  e-mails, or hands everything over to another system in a Kafka topic for each channel: e-mail, SMS, push and in-app
  ([guide](docs/NOTIFICATIONS.md)).
- **Events** — other systems hear about users, roles, permissions and sessions through Kafka
  ([guide](docs/EVENTS.md)).
- **Audit log** — who changed what, when and from where, and what was refused, in signed records that nobody changes
  without leaving a trace ([guide](docs/AUDIT.md)).
- **Support without passwords** — an operator sees what a user sees for fifteen minutes, with a reason, a message to the
  user and the name of the operator in every record ([guide](docs/IMPERSONATION.md)).
- **Personal data** — users take a copy of everything that Janus knows about them, or have it erased, as the LGPD and
  the GDPR ask ([guide](docs/PERSONAL_DATA.md)).
- **Log of the requests** — who asked for what, from where and with what result, in the database, in every line of the
  log and in the traces ([guide](docs/AUDIT.md#every-request)).
- **Resilience** — limits of requests, which many instances share in a Redis, timeouts, retries, circuit breakers and
  queues, so that Janus stays up while something around it does not ([guide](docs/RESILIENCE.md)).
- **Idempotent requests** — an `Idempotency-Key`-based mechanism is available on selected endpoints to help handle
  retries safely.
- **Events and commands** — An outbox tells other systems through Kafka what changed, an inbox takes commands from them
  once each, and what cannot be delivered waits as a dead letter for an operator.
- **Database migrations** — Flyway migrations are configured to run when the application starts.
- **Observability support** — Quarkus health checks, Micrometer/Prometheus metrics, and OpenTelemetry dependencies.
- **Automated tests** — unit and HTTP-level tests using Quarkus testing utilities, REST Assured, Mockito, and AssertJ.

## Technology Stack

| Area                    | Technologies                                           |
|-------------------------|--------------------------------------------------------|
| Language and runtime    | Java 25                                                |
| Framework               | Quarkus 3.40.x                                         |
| Build                   | Maven Wrapper                                          |
| Database                | PostgreSQL, JDBC                                       |
| Schema migrations       | Flyway                                                 |
| Authentication          | JWT, RSA keys, Argon2id                                |
| API                     | REST, JSON, OpenAPI                                    |
| Mapping and boilerplate | MapStruct, Lombok                                      |
| Observability           | OpenTelemetry, Micrometer, Prometheus, SmallRye Health |
| Testing                 | JUnit 5, Quarkus Test, REST Assured, Mockito, AssertJ  |
| Containerization        | Dockerfiles for JVM and native builds                  |

## Architecture

The source code is organized by business module under `org.janus.modules`, with shared domain and infrastructure code
under `org.janus.shared`.

```text
src/main/java/org/janus/
├── configs/                 # JSON, exception, conversion, and mapper configuration
├── modules/
│   ├── authentication/      # Sessions, refresh tokens, and login attempts
│   ├── authorization/       # Roles, permissions, and their assignments
│   ├── bootstrap/           # Initial roles, permissions, and master user setup
│   ├── identity/            # Users and their credentials
│   └── reliability/         # Outbox, inbox, dead letters and idempotency
└── shared/
    ├── domain/              # Shared models, results, paging, errors, and ports
    └── infrastructure/      # JDBC, transactions, security, and idempotency
```

Within modules, the code commonly separates:

- **Adapters** — entry points such as REST controllers and persistence implementations.
- **Application services/use cases** — business operations and orchestration.
- **Domain** — entities and business concepts.
- **Ports** — contracts used to connect application logic to adapters.

## API Overview

The API uses JSON request and response bodies. Most protected resources require a bearer access token in the
`Authorization` header. Endpoints that support idempotency can also accept an `Idempotency-Key` header. All lists have
the same kinds of filters, orders and pages ([guide](docs/LISTS.md)). A request with a field that does not exist, or
with a value that does not fit, is refused with the name of each such field ([rules](docs/VALIDATION.md)).

| Area                              | Base path                           | Main operations                                                                                                                                                                              |
|-----------------------------------|-------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Authentication                    | `/v1/auth`                          | Register, log in with a password (and a second factor, for who has one) or a passkey, renew a session, change your password, confirm who you are, log out here or everywhere                 |
| Password reset                    | `/v1/auth/password-reset`           | Ask for a link by e-mail, and choose another password with it                                                                                                                                |
| E-mail confirmation               | `/v1/auth/email-verification`       | Confirm your e-mail with the link that every new user gets, or ask for another one                                                                                                           |
| Sessions                          | `/v1/session`                       | See and end your own sessions, or those of other users as an operator                                                                                                                        |
| Devices                           | `/v1/device`                        | See what you log in with, trust a device so that it needs no second factor for a while, and throw one out ([guide](docs/DEVICES.md)); as an operator, see and throw out those of other users |
| Second factor                     | `/v1/mfa`                           | Add, confirm and remove an authenticator app, and get recovery codes; as an operator, remove it for who lost it                                                                              |
| Passkeys                          | `/v1/passkey`                       | Add, see, rename and remove your passkeys ([guide for front-ends](docs/PASSKEYS.md)); as an operator, see and remove those of other users                                                    |
| Logins at other systems           | `/v1/social-login`                  | See and remove the accounts at other systems (Google, GitHub…) with which you log in ([guide](docs/SOCIAL_LOGIN.md)); as an operator, see and remove those of any user                       |
| API keys                          | `/v1/api-key`                       | Create, see and revoke the keys of your programs, which go in the header `X-API-Key` ([guide](docs/API_KEYS.md)); as an operator, see and revoke those of others                             |
| Applications (OAuth)              | `/v1/oauth-client`                  | Register the applications that log users in or act for themselves, say where they return to and what they may ask for, and change their secrets                                              |
| Connected applications            | `/v1/connected-application`         | See which applications may use your account and what they may have, and take that away; as an operator, do it for other users                                                                |
| Tokens of applications            | `/oauth2/token`                     | An application gets a token to act for itself, or changes a code or a refresh token for the ones to act for a user (OAuth 2.0). Any API can verify them                                      |
| Logins of applications            | `/oauth2/authorize`                 | An application sends its users here to log in, and gets a code for its tokens (OAuth 2.0 and OpenID Connect, with PKCE). The user decides what it may have                                   |
| User of an application            | `/oauth2/userinfo`                  | Tell an application who logged in to it (OpenID Connect)                                                                                                                                     |
| Logout of applications            | `/oauth2/logout`                    | An application sends its users here to log out of Janus and of the other applications too, and gets them back after it (OpenID Connect RP-Initiated Logout)                                  |
| State of tokens                   | `/oauth2/introspect`                | An API asks whether a token for it is still good, because the user may have logged out (RFC 7662)                                                                                            |
| End of tokens                     | `/oauth2/revoke`                    | An application gives up what it got from a user, for example when the user logs out of it (RFC 7009)                                                                                         |
| Description for applications      | `/.well-known/openid-configuration` | Where everything of OpenID Connect is, and what Janus can do. The same is at `/.well-known/oauth-authorization-server`                                                                       |
| Users                             | `/v1/user`                          | See, update and delete yourself, and change your e-mail; as an operator, create, see, update, (de)activate and delete users, and give them another password or e-mail                        |
| Permissions                       | `/v1/permission`                    | Create, list, retrieve, update, delete, and check permissions                                                                                                                                |
| Roles                             | `/v1/role`                          | Create, list, retrieve, update, delete, and check roles                                                                                                                                      |
| User-role assignments             | `/v1/user-role`                     | Assign roles to users, list and check who has which role, and remove assignments                                                                                                             |
| Role-permission assignments       | `/v1/role-permission`               | Assign, list, update, and remove permissions for roles                                                                                                                                       |
| Groups                            | `/v1/group`                         | Give the same roles to many users at once: who is in a group has the roles of the group ([guide](docs/ACCESS.md#groups))                                                                     |
| Users and groups of other systems | `/scim/v2`                          | Let the system of the human resources, Microsoft Entra ID or Okta create the users, end their access when they leave, and say who is in which group (SCIM 2.0, [guide](docs/SCIM.md))        |
| Access                            | `/v1/access`                        | Check a token, a role or a permission, for the applications and the gateways that leave it to Janus ([guide](docs/ACCESS.md)); as an operator or a system, see what any user may do          |
| Dead letters                      | `/v1/dead-letter`                   | See what could not be delivered, send it again, or throw it away ([guide](docs/DEAD_LETTERS.md))                                                                                             |
| Inbox                             | `/v1/inbox`                         | See what applications asked for in messages, and what became of it ([guide](docs/COMMANDS.md))                                                                                               |
| Outbox                            | `/v1/outbox`                        | See the events that go to other systems, and what became of them ([guide](docs/EVENTS.md#see-what-went))                                                                                     |
| Scheduled jobs                    | `/v1/job`                           | See when the jobs run and what they did, start one, pause it or change its schedule ([guide](docs/JOBS.md))                                                                                  |
| Signing keys                      | `/v1/signing-key`                   | See, rotate and revoke the keys that sign the tokens, which are public at `/.well-known/jwks.json`                                                                                           |
| Audit log                         | `/v1/audit-log`                     | See what you did and what happened to your account; as an operator, see who changed what, when and from where, export it, and check that nobody changed the log ([guide](docs/AUDIT.md))     |
| Request log                       | `/v1/request-log`                   | As an operator, see who asked for what, and what became of it ([guide](docs/AUDIT.md#every-request))                                                                                         |
| Retention                         | `/v1/retention`                     | Choose how long the logs, the runs of the jobs and the messages stay, and whether they ever go away ([guide](docs/RETENTION.md))                                                             |

Every endpoint, field and refusal is in the description of the API. The tests compare the answers that they get with it,
so it does not promise what Janus does not do.

| Where                                | What it is                                                                         |
|--------------------------------------|------------------------------------------------------------------------------------|
| `http://localhost:8080/docs`         | [Scalar](https://scalar.com), to read and to copy examples in many languages       |
| `http://localhost:8080/q/swagger-ui` | [Swagger UI](https://swagger.io/tools/swagger-ui/), to try the endpoints           |
| `http://localhost:8080/q/openapi`    | The document itself, for the tools that generate clients. JSON with `?format=json` |

`API_DOCS_ENABLED=false` hides all of them.

### Pages

People use these in the browser. The links of the e-mails open them, so an application does not have to make its own.

| Page                     | What it is for                                                                             |
|--------------------------|--------------------------------------------------------------------------------------------|
| `/login`                 | Log in with a password, and the code of who has a second factor, or with a passkey         |
| `/login/with/{provider}` | Log in with an account at another system, such as `google` ([guide](docs/SOCIAL_LOGIN.md)) |
| `/login/confirm`         | Prove again who one is, when an application wants a recent login                           |
| `/login/account`         | Choose who goes on, when an application asks for it                                        |
| `/register`              | Create an account, unless `REGISTRATION_ENABLED` is `false`                                |
| `/logout`                | Log out, which ends the session everywhere                                                 |
| `/account`               | See who is logged in                                                                       |
| `/account/applications`  | See which applications use the account and what they may have, and remove them             |
| `/account/logins`        | See, add and remove the accounts at other systems with which one logs in                   |
| `/confirm-email`         | Confirm an e-mail address, or ask for another link to do it                                |
| `/forgot-password`       | Get a link by e-mail to choose another password                                            |
| `/reset-password`        | Choose the password, with that link or with the one of an invitation                       |

## Prerequisites

- JDK 25
- Git
- Docker, if you want to run PostgreSQL in a container
- OpenSSL, to generate the encryption key outside development

## See It Work

With Docker, and nothing else, this starts Janus with PostgreSQL, Kafka, Redis and a mail server that keeps all e-mails
for itself:

```bash
docker compose up --build
```

| Where                            | What                                                               |
|----------------------------------|--------------------------------------------------------------------|
| <http://localhost:8080/account>  | The pages: log in as `admin@janus.local` with `MasterPassword123!` |
| <http://localhost:8080/docs>     | The API, to read and to try                                        |
| <http://localhost:8025>          | The e-mails that Janus sends                                       |
| <http://localhost:9000/q/health> | How it is                                                          |

With `-f compose.yaml -f compose.observability.yaml` there are also dashboards, traces, logs and alerts. See
[Observability](../ops/docs/OBSERVABILITY.md#see-it).

## Getting Started

### 1. Clone the repository

```bash
git clone <repository-url>
cd janus
```

Replace `<repository-url>` with the repository's Git URL.

### 2. Start PostgreSQL

[`compose.yaml`](../ops/docker/compose.yaml) has everything that Janus can use. For the development mode the database is
enough, and `kafka`, `redis` and `mailpit` are there when you need them:

```bash
docker compose up -d postgres
```

Tell the application where it is:

```bash
export QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5432/janus
export QUARKUS_DATASOURCE_USERNAME=janus
export QUARKUS_DATASOURCE_PASSWORD=janus
```

Flyway is configured to apply the SQL migrations in `src/main/resources/db/migrations` during startup.

### 3. Configure the secrets

In development mode nothing is needed: the application uses a public encryption key and creates the master user
`admin@janus.local` with the password `MasterPassword123!`.

Everywhere else the application has no default for these and does not start without them:

| Variable                          | What it is                                                                       |
|-----------------------------------|----------------------------------------------------------------------------------|
| `JANUS_ISSUER`                    | Public address of the installation, for example `https://id.example.com`         |
| `JANUS_ENCRYPTION_KEY`            | Encrypts the secrets of the database. Generate it with `openssl rand -base64 32` |
| `JANUS_BOOTSTRAP_MASTER_PASSWORD` | Password of the master user. Only the first start needs it                       |
| `QUARKUS_DATASOURCE_JDBC_URL`     | For example `jdbc:postgresql://localhost:5432/janus`                             |
| `QUARKUS_DATASOURCE_USERNAME`     | User of the database                                                             |
| `QUARKUS_DATASOURCE_PASSWORD`     | Password of the database                                                         |

`JANUS_BOOTSTRAP_MASTER_EMAIL`, `JANUS_BOOTSTRAP_MASTER_USERNAME` and `JANUS_BOOTSTRAP_MASTER_FULL_NAME` change who the
master user is. Use an e-mail address that you control. The master user is there to let the others in: once somebody
else has the role `master`, you may delete it. If nobody has the role anymore, the next start creates the user again.

[Configuration](docs/CONFIGURATION.md) has everything else, such as the mail server, the sites that may call the API,
the second factor for operators and the events for other systems.

The RSA keys that sign the tokens are created by the application, which stores them encrypted and publishes the public
halves at `/.well-known/jwks.json`.

Roles and permissions are created from the `janus.bootstrap` section of `src/main/resources/application.yaml`.

### 4. Run the application

Start Quarkus in development mode:

```bash
./mvnw quarkus:dev
```

On Windows, use `mvnw.cmd quarkus:dev`.

By default, the HTTP server listens on port `8080`. Only the sites in `FRONT_URL` (separated by commas)
may call the API from a page: `http://localhost:3000` in development, none otherwise.

## Testing

Run the test suite with:

```bash
./mvnw test
```

The test suite includes coverage for authentication, token/session services, users and credentials, authorization
operations, Inbox operations, repositories, and application use cases. Ensure the required database and test
configuration are available before running the tests; this repository does not currently include a Compose-based test
environment.

The tests in [`e2e`](e2e) use Janus in a real browser, as people and other applications do. See the
[testing guide](docs/TESTING.md#tests-in-the-browser).

## Packaging and Docker

The [`Dockerfile`](../ops/docker/api/Dockerfile) builds the image from the source, without a JDK on your machine:

```bash
docker build -t janus:local .
```

The image runs as a user without a name and writes nothing but to `/tmp`, where Java puts the native library of Argon2.
So it works with a file system that is `read-only`, and with a `/tmp` that is not `noexec`. Port 8080 is for everybody,
and port 9000 (health and metrics) only for operators. It needs the variables of
[Configure the secrets](#3-configure-the-secrets).

`./mvnw package` builds only the application, in `target/quarkus-app`, and `src/main/docker/Dockerfile.jvm` makes an
image from that.

## Current Scope Notes

Some areas have supporting domain/application code or database schema but are not yet exposed as complete REST APIs. In
particular, the current `SessionController` and `OutboxController` are placeholders. Review the source and generated
OpenAPI document before relying on a specific endpoint or integration in another system.

## Security Notes

- Keep the encryption key, database passwords, and bootstrap credentials out of source control.
- Replace sample and default bootstrap credentials before any shared or production deployment.
- Use HTTPS and an appropriate secret-management system outside local development.
- Verify JWT issuer, token lifetimes, CORS origins, role/permission assignments, and endpoint authorization rules for
  each environment.

## License

No license file was present in the supplied repository archive. Add a `LICENSE` file if you intend to publish the
project with an explicit license.
