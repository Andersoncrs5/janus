# The API

This is the heart of Janus: it keeps the users, checks who they are, says what they may do, and logs them in for other
applications. It also has the pages where people log in. [The project](../README.md) has other parts around it.

It is one application in Java 25 and Quarkus with a PostgreSQL behind it. Kafka and Redis help when they are there.

## Run it

**Only look at it?** Docker is enough. In `ops/docker`:

```bash
docker compose up --build --wait
```

**Change it?** Then you want the development mode, which starts again when you save a file. You need a JDK 25 and a
database:

```bash
docker compose --file ../ops/docker/compose.yaml up --detach postgres
export QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://localhost:5432/janus
export QUARKUS_DATASOURCE_USERNAME=janus QUARKUS_DATASOURCE_PASSWORD=janus
./mvnw quarkus:dev
```

On Windows, use `mvnw.cmd`. The same file has `kafka`, `redis` and `mailpit` for when you need them.

| Where                                 | What it is                                                                            |
|---------------------------------------|---------------------------------------------------------------------------------------|
| <http://localhost:8080/account>       | The pages: log in as `admin@janus.local` with `MasterPassword123!`                    |
| <http://localhost:8080/docs>          | [Scalar](https://scalar.com): the API, to read and to copy examples in many languages |
| <http://localhost:8080/q/swagger-ui>  | [Swagger UI](https://swagger.io/tools/swagger-ui/): the API, to try                   |
| <http://localhost:8080/q/openapi>     | Its description for tools that generate clients. JSON with `?format=json`             |
| <http://localhost:8080/asyncapi.yaml> | The description of the [events](docs/EVENTS.md) and [commands](docs/COMMANDS.md)      |
| <http://localhost:9000/q/health>      | How it is, and at `/q/metrics` the numbers. This port is only for operators           |

`API_DOCS_ENABLED=false` hides the descriptions.

## A first request

```bash
TOKEN=$(curl -s http://localhost:8080/v1/auth/login -H "Content-Type: application/json" \
  -d '{"email": "admin@janus.local", "password": "MasterPassword123!"}' | jq -r .data.token)

curl "http://localhost:8080/v1/user?fullName=ana&createdAt_min=2026-01-01T00:00:00Z&orders=fullName,createdAt:desc" \
  -H "Authorization: Bearer $TOKEN"
```

All requests have the same rules:

- **Bodies are JSON**, and answers have what you asked for in `data`. Lists have their rows in `content`.
- **A token goes in `Authorization: Bearer`.** It works for 15 minutes. Programs use an [API key](docs/API_KEYS.md).
- **What changes something needs an `Idempotency-Key`**, a new one for each thing that you do. When the network breaks,
  send the same request with the same key again: it happens once. Only logins and SCIM do without.
- **Lists** have [filters, orders and pages](docs/LISTS.md) that work the same everywhere.
- **A refusal says what is wrong**, field by field, in the format of [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457).
  A field or a parameter that does not exist is wrong too ([rules](docs/VALIDATION.md)).
- **Too many requests** get 429 and `Retry-After` ([limits](docs/RESILIENCE.md#limits-of-requests)).

## API Overview

Every endpoint, field and refusal is in the description at `/docs`. The tests compare each answer that they get with it,
so it does not promise what Janus does not do.

### For people

| Path                                            | What it is for                                                                                                         |
|-------------------------------------------------|------------------------------------------------------------------------------------------------------------------------|
| `/v1/auth`                                      | Register, log in with a password and a second factor, renew a session, change the password, log out here or everywhere |
| `/v1/auth/passkey`, `/v1/auth/provider`         | Log in with a [passkey](docs/PASSKEYS.md), and see which [other accounts](docs/SOCIAL_LOGIN.md) one may log in with    |
| `/v1/auth/step-up`                              | Prove again who one is, before something that matters                                                                  |
| `/v1/auth/password-reset`                       | Ask for a link by e-mail, and choose another password with it                                                          |
| `/v1/auth/email-verification`                   | Confirm an e-mail address, or ask for another link to do it                                                            |
| `/v1/user/me`                                   | See and change oneself, take a copy of everything, or be erased ([personal data](docs/PERSONAL_DATA.md))               |
| `/v1/mfa`, `/v1/passkey`                        | Add and remove an authenticator app, recovery codes and passkeys                                                       |
| `/v1/session/me`, `/v1/device`                  | See where one is logged in and with what, trust a [device](docs/DEVICES.md), and throw one out                         |
| `/v1/social-login`, `/v1/connected-application` | See and remove the accounts that one logs in with, and the applications that one lets in                               |
| `/v1/access/me`                                 | See what one may do                                                                                                    |

### For applications

| Path                                    | What it is for                                                                                                   |
|-----------------------------------------|------------------------------------------------------------------------------------------------------------------|
| `/oauth2/authorize`, `/oauth2/token`    | Log users in, and get tokens for them or for the application itself ([OAuth and OpenID Connect](docs/OAUTH.md))  |
| `/oauth2/userinfo`, `/oauth2/logout`    | Ask who logged in, and log them out everywhere                                                                   |
| `/oauth2/introspect`, `/oauth2/revoke`  | Ask whether a token is still good, and give it up                                                                |
| `/.well-known/openid-configuration`     | Where all of that is, for libraries                                                                              |
| `/.well-known/jwks.json`                | The public keys, to check tokens without asking                                                                  |
| `/v1/access/verify`, `/v1/access/check` | Let a gateway or an application ask who somebody is and whether they may do something ([access](docs/ACCESS.md)) |
| `/v1/api-key`                           | Keys for programs, with some of the permissions of who made them ([API keys](docs/API_KEYS.md))                  |

### For operators

| Path                                                | What it is for                                                                                            |
|-----------------------------------------------------|-----------------------------------------------------------------------------------------------------------|
| `/v1/user`                                          | Create, find, change, turn off and delete users                                                           |
| `/v1/user/{id}/impersonation`                       | See what a user sees, for some minutes and with a reason ([support](docs/IMPERSONATION.md))               |
| `/v1/role`, `/v1/permission`                        | What one can do in Janus and in your applications, and what goes together                                 |
| `/v1/role-permission`, `/v1/user-role`, `/v1/group` | Which role has which permission, and who has which role, one by one or in [groups](docs/ACCESS.md#groups) |
| `/v1/oauth-client`                                  | The applications that log users in, and their secrets                                                     |
| `/v1/audit-log`, `/v1/request-log`                  | Who did what, who asked for what, and whether somebody changed the log ([audit](docs/AUDIT.md))           |
| `/v1/outbox`, `/v1/inbox`, `/v1/dead-letter`        | What went to other systems, what they asked for, and [what did not work](docs/DEAD_LETTERS.md)            |
| `/v1/job`                                           | See what the [jobs](docs/JOBS.md) did, run one, pause it or change when it runs                           |
| `/v1/retention`                                     | How long logs and messages stay ([retention](docs/RETENTION.md))                                          |
| `/v1/signing-key`                                   | Change the keys that sign the tokens                                                                      |

### For other systems

| Path       | What it is for                                                                                                                                                    |
|------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `/scim/v2` | The system of the human resources, Microsoft Entra ID or Okta creates users, puts them in groups and ends their access on the last day ([SCIM 2.0](docs/SCIM.md)) |
| Kafka      | [Events](docs/EVENTS.md) about everything that changes, [commands](docs/COMMANDS.md) to change it, and [messages to send](docs/NOTIFICATIONS.md) to users         |

### Pages

People use these in the browser. The links of the e-mails open them, so an application does not have to make its own.

| Page                                       | What it is for                                                                                                              |
|--------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------|
| `/login`, `/register`, `/logout`           | Log in with a password, a second factor or a passkey, create an account (unless `REGISTRATION_ENABLED` is `false`), log out |
| `/login/with/{provider}`                   | Log in with an account somewhere else, such as `google`                                                                     |
| `/login/confirm`, `/login/account`         | Prove again who one is, or choose who goes on, when an application asks for it                                              |
| `/account`                                 | See who is logged in                                                                                                        |
| `/account/applications`, `/account/logins` | See and remove the applications that use the account, and the accounts somewhere else that log in to it                     |
| `/account/data`                            | Take a copy of everything that Janus knows, or have it erased                                                               |
| `/confirm-email`                           | Confirm an e-mail address, or ask for another link to do it                                                                 |
| `/forgot-password`, `/reset-password`      | Get a link to choose another password, and choose it. An invitation uses the second one too                                 |

## Configure the secrets

In development mode, nothing is needed. Everywhere else Janus does not start without these:

| Variable                          | What it is                                                                       |
|-----------------------------------|----------------------------------------------------------------------------------|
| `JANUS_ISSUER`                    | Public address of the installation, for example `https://id.example.com`         |
| `JANUS_ENCRYPTION_KEY`            | Encrypts the secrets of the database. Generate it with `openssl rand -base64 32` |
| `JANUS_BOOTSTRAP_MASTER_PASSWORD` | Password of the master user. Only the first start needs it                       |
| `QUARKUS_DATASOURCE_JDBC_URL`     | For example `jdbc:postgresql://localhost:5432/janus`                             |
| `QUARKUS_DATASOURCE_USERNAME`     | User of the database                                                             |
| `QUARKUS_DATASOURCE_PASSWORD`     | Password of the database                                                         |

`JANUS_BOOTSTRAP_MASTER_EMAIL`, `_USERNAME` and `_FULL_NAME` change who the master user is. Use an e-mail address that
you control. The master user is there to let the others in: once somebody else has the role `master`, you may delete it.
If nobody has the role anymore, the next start creates the user again.

[Configuration](docs/CONFIGURATION.md) has everything else, and [Security](docs/SECURITY.md#before-other-people-use-it)
a list of what to do before other people use it.

## Work on it

```text
api/
├── src/main/java/org/janus/
│   ├── modules/    21 of them, such as identity, authorization, oauth and scim, each with its own layers
│   └── shared/     what all of them use
├── src/main/resources/
│   ├── application.yaml   every setting, with a comment
│   ├── db/migrations/     the tables
│   ├── templates/         what the pages and the e-mails say
│   ├── pages/             how the pages look, and what they do in the browser
│   └── META-INF/          openapi.yaml and asyncapi.yaml, with what the code does not say
├── src/test/java/  the tests. Some of them look at the architecture and at the guides
├── e2e/            tests in a real browser
├── examples/       an application that uses Janus
├── config/         rules for the code
└── docs/           guides
```

```bash
./mvnw test                            # all tests. -Dgroups=unit for the quick ones
./mvnw spotless:apply                  # formats the code
./mvnw verify -Pquality -DskipTests    # Checkstyle, PMD, SpotBugs, Find Security Bugs
./mvnw package                         # builds it, in target/quarkus-app
docker build --file ../ops/docker/api/Dockerfile --tag janus:local .    # or its image, without a JDK
```

[Contributing](../CONTRIBUTING.md) says where a change goes, [Architecture](docs/ARCHITECTURE.md) how the parts fit
together, and [Testing](docs/TESTING.md) how a test looks.

## All guides

| About          | Guides                                                                                                                                                                                    |
|----------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Applications   | [A new application](docs/FIRST_APPLICATION.md), [OAuth and OpenID Connect](docs/OAUTH.md), [Access](docs/ACCESS.md), [API keys](docs/API_KEYS.md)                                         |
| People         | [Passkeys](docs/PASSKEYS.md), [Devices](docs/DEVICES.md), [Logins at other systems](docs/SOCIAL_LOGIN.md), [Personal data](docs/PERSONAL_DATA.md), [Notifications](docs/NOTIFICATIONS.md) |
| Operators      | [Audit](docs/AUDIT.md), [Support](docs/IMPERSONATION.md), [Jobs](docs/JOBS.md), [Dead letters](docs/DEAD_LETTERS.md), [Retention](docs/RETENTION.md)                                      |
| Other systems  | [SCIM](docs/SCIM.md), [Events](docs/EVENTS.md), [Commands](docs/COMMANDS.md)                                                                                                              |
| Each request   | [Lists](docs/LISTS.md), [Validation](docs/VALIDATION.md), [Resilience](docs/RESILIENCE.md)                                                                                                |
| Running it     | [Configuration](docs/CONFIGURATION.md), [Security](docs/SECURITY.md), [Ops](../ops/README.md)                                                                                             |
| How it is made | [Architecture](docs/ARCHITECTURE.md), [Decisions](docs/decisions/README.md), [Testing](docs/TESTING.md), [Upgrading](docs/UPGRADING.md), [Roadmap](docs/ROADMAP.md)                       |
