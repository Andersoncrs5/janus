# Upgrading

What somebody has to do who used an older version. Everything that is only new is in the [README](../README.md) and in
the guides.

## From the first version

The first version is what was on the main branch before Janus had a release: users, roles, permissions, a login with
tokens, and an inbox. Almost everything around it is another one, so begin with the settings, then the database, then
the applications.

The files are in other places, too, for who builds Janus or has changes of their own. Everything of the API is in `api`,
with the same names as before: `./mvnw` starts there. The `Dockerfile` and the Compose file are in `ops/docker`, and
Docker Compose starts there.

### 1. The settings

Janus does not start without these any more, because the first version had values for them that everybody can read:

| Variable                          | What it is                                                       |
|-----------------------------------|------------------------------------------------------------------|
| `JANUS_ISSUER`                    | The public address, such as `https://id.example.com`             |
| `JANUS_ENCRYPTION_KEY`            | `openssl rand -base64 32`. Encrypts what Janus has to read again |
| `JANUS_BOOTSTRAP_MASTER_PASSWORD` | Of the first operator. Only the first start needs it             |
| `QUARKUS_DATASOURCE_*`            | The address, the user and the password of the database           |

| Before                                  | Now                                                                                               |
|-----------------------------------------|---------------------------------------------------------------------------------------------------|
| `privateKey.pem` and `publicKey.pem`    | Gone. Janus makes the keys, renews them and publishes the public ones at `/.well-known/jwks.json` |
| The issuer `https://janus.api`          | `JANUS_ISSUER`                                                                                    |
| `quarkus.security.jwt.exp.*`            | `janus.security.token.access-lifetime` and what is [next to it](CONFIGURATION.md)                 |
| `FRONT_URL` is `http://localhost:3000`  | Only in development. Anywhere else no site may call the API until you say which. No `*`           |
| The first operator is `admin@gmail.com` | `admin@janus.local`, or `JANUS_BOOTSTRAP_MASTER_EMAIL`                                            |
| Health and metrics are at port 8080     | At port 9000, for operators only                                                                  |
| The network says where a client is      | Name the proxies in `TRUSTED_PROXIES`. Nobody believes `X-Forwarded-For` from others              |

**Whoever had the old `privateKey.pem` can write tokens for the first version.** It was in the repository, so do not
leave one running.

### 2. The database

There is no way from the old tables to the new ones: the migrations are one file now, and Flyway stops when it finds
the others. Start with an empty database. With Docker Compose:

```bash
cd ops/docker
docker compose down --volumes
docker compose up --build
```

To keep the users, create them again with [SCIM](SCIM.md) or with the command `user.create` ([Commands](COMMANDS.md)).
They choose a password with a link by e-mail. The old hashes stay where they are.

### 3. The applications

#### Tokens

- An access token works for 15 minutes, and not for 24 hours. Send the refresh token to `POST /v1/auth/refresh` for the
  next ones. It works once: the answer has another one.
- A session that ends takes its tokens with it, at once. Before, they worked until their time was over.
- Whoever checks the tokens gets the keys from `/.well-known/jwks.json`, by the `kid` of the token.
- A token is not enough for everything: to change the password or to add a passkey, somebody has to have proven who
  they are a short while ago. The answer is 401 with the code `insufficient_user_authentication`, and
  `POST /v1/auth/step-up` helps.
- The answer of `POST /v1/auth/login` has a `status`. Only `AUTHENTICATED` comes with tokens. With a second factor it is
  `MFA_REQUIRED`, and the tokens come from `POST /v1/auth/login/mfa`.

#### Refusals

What went well looks as before. A refusal is `application/problem+json`, with a `code` for programs and the name of each
field that does not fit ([what it looks like](VALIDATION.md#what-an-answer-looks-like)). There is no `success: false`
any more.

| What                                                    | Before            | Now                                      |
|---------------------------------------------------------|-------------------|------------------------------------------|
| Something that did not exist before was created         | 200               | 201                                      |
| A field or a parameter that does not exist              | Ignored           | 400                                      |
| `"true"` for `true`, a number for a text, a field twice | Accepted          | 400                                      |
| No `Idempotency-Key` for a change                       | Accepted          | 400. It is a UUID. Only logins need none |
| The same `Idempotency-Key` for another request          | Nobody noticed    | 422                                      |
| An old `version`                                        | The last one wins | 409                                      |
| Too many requests                                       | Accepted          | 429 with `Retry-After`                   |

#### Addresses

| Before                                         | Now                                                                 |
|------------------------------------------------|---------------------------------------------------------------------|
| `DELETE /api/v1/refresh-token/me`              | `POST /v1/auth/logout-all`, or `DELETE /v1/session/me`              |
| `DELETE /api/v1/refresh-token/{id}`            | `DELETE /v1/session/me/{id}`                                        |
| `PATCH /v1/user-credentials/{userId}`          | `PUT /v1/auth/password`, or for others `PUT /v1/user/{id}/password` |
| `GET /v1/inbox/exists/…`, `GET /v1/inbox/by-…` | `GET /v1/inbox?messageId=…`                                         |
| `PATCH` and `DELETE /v1/inbox/{id}`            | Gone. Nobody writes another past                                    |

#### Lists

- `createdAtMin` is `createdAt_min`, and so is every other range: `version_min`, `version_max`.
- `name=adm` finds what has that somewhere. `name_match` says something else: `EXACT`, `STARTS_WITH`, …
- The order is `orders=name,createdAt:asc`. Without it, the newest comes first.
- The pages are as before. [Lists](LISTS.md) has all of it.

#### Names

Everything is in English. The role `ADMINISTRADOR` is `ADMINISTRATOR`, and the permissions have other names. What a
program looks at, their `slug`, is the same, except for these:

| Before                                           | Now                                    |
|--------------------------------------------------|----------------------------------------|
| `refresh-tokens:revoke`, `refresh-tokens:delete` | `sessions:revoke`, for those of others |
| `reliability:inbox:read`                         | `inbox:read`                           |
| The other `reliability:inbox:*`                  | Gone, with what they allowed           |

The `module` and the `resource` of a permission are any word, no longer one of a list. A role or a permission that came
with Janus cannot be changed through the API, and nobody else can have `isSystem`.

#### Users

- A username has letters, numbers and `.`, `_`, `-`, and is not an e-mail address. Names have no line breaks.
- A password needs [to be hard to guess](SECURITY.md), and not to have some kinds of characters.
- `GET /v1/user` only shows who is active. Add `isActive=false` for the others.
- `DELETE /v1/user` and `DELETE /v1/user/{userId}` keep the row for 30 days, and then erase what is personal in it
  (`ERASE_DELETED_USERS_AFTER`).

### 4. After it

- [ ] Log in as the first operator, confirm the e-mail address, and add a second factor.
- [ ] Give the operators [the new permissions](ACCESS.md) that they need. `ADMINISTRATOR` has most of them.
- [ ] Create [the topics](EVENTS.md) before you set `EVENTS_ENABLED`.
- [ ] Look at `http://localhost:9000/q/health` and at [what to do before other people use
      it](SECURITY.md#before-other-people-use-it).
