# Configuration

Janus reads its settings from environment variables. In development mode (`./mvnw quarkus:dev`) all of them have a
default that works on your machine.

## Needed everywhere else

The application does not start without these.

| Variable                          | What it is                                                                                                                                                                    |
|-----------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `JANUS_ISSUER`                    | Public address of the installation, for example `https://id.example.com`, with a domain only for it and no path. It goes in the tokens, and other systems find the keys there |
| `JANUS_ENCRYPTION_KEY`            | Encrypts the secrets of the database. Generate it with `openssl rand -base64 32`, and keep a copy: without it nobody reads the signing keys and the authenticator apps again  |
| `JANUS_BOOTSTRAP_MASTER_PASSWORD` | Password of the first user. Only needed while nobody has the role `master`                                                                                                    |
| `QUARKUS_DATASOURCE_JDBC_URL`     | For example `jdbc:postgresql://localhost:5432/janus`                                                                                                                          |
| `QUARKUS_DATASOURCE_USERNAME`     | User of the database, who owns the schema: the application creates and changes the tables by itself                                                                           |
| `QUARKUS_DATASOURCE_PASSWORD`     | Password of the database                                                                                                                                                      |

`QUARKUS_FLYWAY_USERNAME` and `QUARKUS_FLYWAY_PASSWORD` can give the migrations another user, who owns the schema. Then
the one of the application only needs to read and write the tables.

`JANUS_BOOTSTRAP_MASTER_EMAIL` (`admin@janus.local`), `JANUS_BOOTSTRAP_MASTER_USERNAME` (`admin`) and
`JANUS_BOOTSTRAP_MASTER_FULL_NAME` say who the first user is.

## Around the application

| Variable              | Default                         | What it is                                                                                                                                                                                                                               |
|-----------------------|---------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `FRONT_URL`           |                                 | Sites whose pages may call the API and use passkeys, separated by commas, for example `https://app.example.com`. Each one by its name: a `*` or a pattern stops the start                                                                |
| `TRUSTED_PROXIES`     | `127.0.0.1`                     | Addresses, networks or names of the proxies in front of the application. `X-Forwarded-For` only counts when it comes from them, and the limits for who guesses passwords need the real address                                           |
| `BRAND_NAME`          | `Janus`                         | What the users see in the e-mails, in the authenticator apps and when they create a passkey                                                                                                                                              |
| `RESET_PASSWORD_PAGE` | `<JANUS_ISSUER>/reset-password` | The page that the links to choose a password open, with a `token` in the query. Janus has one. Another one sends the token and the password to `POST /v1/auth/password-reset/complete`                                                   |
| `CONFIRM_EMAIL_PAGE`  | `<JANUS_ISSUER>/confirm-email`  | The page that the links to confirm an e-mail open, with a `token` in the query. Janus has one. Another one sends the token to `POST /v1/auth/email-verification/complete`, after a click: some mail servers open the links to check them |
| `JOBS_TIME_ZONE`      | `UTC`                           | The time zone of the schedules of the [jobs](JOBS.md), such as `America/Sao_Paulo`                                                                                                                                                       |
| `JOB_RETRIES`         | `5`                             | How often a [job](JOBS.md) that failed runs again before it waits for its schedule: after 1, 2, 4, 8 and 16 minutes                                                                                                                      |
| `HOSTNAME`            | `local`                         | What the history of the jobs calls this instance. Docker and Kubernetes set it                                                                                                                                                           |

## Who gets in

| Variable                   | Default                | What it is                                                                                                                                              |
|----------------------------|------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------|
| `REGISTRATION_ENABLED`     | `true`                 | Whether anybody can create an account for themselves. Operators always can create users                                                                 |
| `SCIM_TRUSTED_EMAILS`      | `false`                | Whether the e-mails that [another system sends through SCIM](SCIM.md#users) count as confirmed                                                          |
| `UNUSUAL_LOGIN_ALERTS`     | `true`                 | Whether the users hear about [logins that are not as always](SECURITY.md)                                                                               |
| `IMPERSONATION_ENABLED`    | `true`                 | Whether an operator with `users:impersonate` may [act as a user](IMPERSONATION.md)                                                                      |
| `IMPERSONATION_LIFETIME`   | `PT15M`                | How long at a time                                                                                                                                      |
| `IMPERSONATION_TELLS_USER` | `true`                 | Whether the user hears about it, with the reason                                                                                                        |
| `REQUIRE_VERIFIED_EMAIL`   | `false`                | Whether only who confirmed the e-mail may log in. Turn it on once the mail server works, and confirm your own e-mail before                             |
| `MFA_REQUIRED_ROLES`       |                        | Slugs of the roles that only work after a login with a second factor or a passkey. `admin,master` is a good choice                                      |
| `PASSKEY_DOMAIN`           | host of `JANUS_ISSUER` | The domain that the passkeys belong to, for example `example.com` to use them in `app.example.com` too. **All the passkeys stop working if it changes** |
| `DEVICES_PER_USER`         | `100`                  | How many [devices](DEVICES.md) Janus remembers of a user. The ones that nobody used for the longest time go first                                       |
| `DEVICE_TRUST_ENABLED`     | `true`                 | Whether a device that the user trusts needs no second factor                                                                                            |
| `DEVICE_TRUST_FOR`         | `P30D`                 | For how long the user trusts it at a time                                                                                                               |

## Logins at other systems

People may get in with an account that they have at one of these systems. Each one works once it has the id and the
secret that it gives to who registers Janus there; the address to register is
`{JANUS_ISSUER}/login/with/{provider}/callback`, for example `https://id.example.com/login/with/google/callback`.

| Variable                  | Default              | What it is                                                                                                                                                                                  |
|---------------------------|----------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `GOOGLE_CLIENT_ID`        |                      | Google, from the [Google Cloud console](https://console.cloud.google.com/apis/credentials)                                                                                                  |
| `GOOGLE_CLIENT_SECRET`    |                      | Its secret                                                                                                                                                                                  |
| `MICROSOFT_CLIENT_ID`     |                      | Microsoft, from the [Entra admin center](https://entra.microsoft.com) under App registrations                                                                                               |
| `MICROSOFT_CLIENT_SECRET` |                      | Its secret. It has an end: write down when                                                                                                                                                  |
| `MICROSOFT_TENANT`        | `common`             | Who may log in: `common` is everybody, `organizations` only who has an account at work or at school, `consumers` only the others, and the id or a domain of a company only the people of it |
| `LINKEDIN_CLIENT_ID`      |                      | LinkedIn, from the [developer portal](https://www.linkedin.com/developers/apps), with the product "Sign In with LinkedIn using OpenID Connect"                                              |
| `LINKEDIN_CLIENT_SECRET`  |                      | Its secret                                                                                                                                                                                  |
| `GITLAB_CLIENT_ID`        |                      | GitLab, from [your applications](https://gitlab.com/-/user_settings/applications), with the scopes `openid`, `email` and `profile`                                                          |
| `GITLAB_CLIENT_SECRET`    |                      | Its secret                                                                                                                                                                                  |
| `GITLAB_ADDRESS`          | `https://gitlab.com` | The address of a GitLab of your own                                                                                                                                                         |
| `APPLE_CLIENT_ID`         |                      | Apple: the "Services ID", from [Certificates, Identifiers & Profiles](https://developer.apple.com/account/resources/identifiers/list/serviceId)                                             |
| `APPLE_TEAM_ID`           |                      | The id of your team there                                                                                                                                                                   |
| `APPLE_KEY_ID`            |                      | The id of a key for "Sign in with Apple"                                                                                                                                                    |
| `APPLE_PRIVATE_KEY`       |                      | The text of the .p8 file of that key. The lines may be joined with `\n`                                                                                                                     |
| `GITHUB_CLIENT_ID`        |                      | GitHub, from [an OAuth app](https://github.com/settings/developers)                                                                                                                         |
| `GITHUB_CLIENT_SECRET`    |                      | Its secret                                                                                                                                                                                  |
| `GITHUB_ADDRESS`          | `https://github.com` | The address of a GitHub Enterprise Server                                                                                                                                                   |
| `DISCORD_CLIENT_ID`       |                      | Discord, from the [developer portal](https://discord.com/developers/applications) under OAuth2                                                                                              |
| `DISCORD_CLIENT_SECRET`   |                      | Its secret                                                                                                                                                                                  |
| `FACEBOOK_CLIENT_ID`      |                      | Facebook, from [Meta for Developers](https://developers.facebook.com/apps): the id of an app with the product "Facebook Login"                                                              |
| `FACEBOOK_CLIENT_SECRET`  |                      | The secret of the app                                                                                                                                                                       |
| `X_CLIENT_ID`             |                      | X, from the [developer portal](https://developer.x.com/en/portal/dashboard): an app of the type "Web App" that may ask for the e-mail of the people                                         |
| `X_CLIENT_SECRET`         |                      | Its secret                                                                                                                                                                                  |

Any other system that speaks OpenID Connect, such as Keycloak, Okta or Auth0, takes four settings and a short name that
you choose, here `ACME`. The name is in the address to register, and people are known by it: do not change it later.

| Variable                               | Default                | What it is                                                                    |
|----------------------------------------|------------------------|-------------------------------------------------------------------------------|
| `JANUS_SOCIAL_OIDC_ACME_NAME`          |                        | What people read on the button                                                |
| `JANUS_SOCIAL_OIDC_ACME_ISSUER`        |                        | Its address, as `/.well-known/openid-configuration` below it says in `issuer` |
| `JANUS_SOCIAL_OIDC_ACME_CLIENT_ID`     |                        | What it calls Janus                                                           |
| `JANUS_SOCIAL_OIDC_ACME_CLIENT_SECRET` |                        | Its secret                                                                    |
| `JANUS_SOCIAL_OIDC_ACME_SCOPES`        | `openid,email,profile` | What Janus asks for                                                           |

## How much Janus takes

[Resilience](RESILIENCE.md) has the whole story.

| Variable                     | Default              | What it is                                                                                                                                                                                            |
|------------------------------|----------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `RATE_LIMIT_ENABLED`         | `true`               | Whether Janus counts requests. Turn it off if something in front of it does                                                                                                                           |
| `RATE_LIMIT_PER_ADDRESS`     | `1200`               | Requests that one address may send in a minute                                                                                                                                                        |
| `RATE_LIMIT_SIGN_IN`         | `120`                | Requests with passwords, codes, passkeys, links by e-mail and new accounts that one address may send in a minute                                                                                      |
| `RATE_LIMIT_PER_CALLER`      | `1200`               | Requests that one user, API key or application may send in a minute, wherever they come from                                                                                                          |
| `RATE_LIMIT_EXEMPT`          |                      | Addresses and networks that may send as much as they want, separated by commas, such as `10.0.0.0/8`. Think of a gateway, and of the server of an application that logs its users in                  |
| `QUARKUS_REDIS_HOSTS`        |                      | The [Redis](RESILIENCE.md#many-instances) where all instances count the requests together, such as `redis://user:password@redis:6379`, or `rediss://` with TLS. Without it each one counts for itself |
| `RATE_LIMIT_REDIS_TIMEOUT`   | `PT0.1S`             | How long a request waits for Redis, each time                                                                                                                                                         |
| `RATE_LIMIT_REDIS_RETRIES`   | `1`                  | How often to ask Redis again when it did not answer                                                                                                                                                   |
| `RATE_LIMIT_REDIS_PAUSE`     | `PT10S`              | How long nobody asks Redis when it does not work                                                                                                                                                      |
| `RATE_LIMIT_REDIS_PREFIX`    | `janus:limits:`      | How the keys in Redis start                                                                                                                                                                           |
| `PASSWORDS_AT_ONCE`          | number of processors | How many passwords are hashed at the same time. Each one takes 64 MB                                                                                                                                  |
| `DATABASE_STATEMENT_TIMEOUT` | `30s`                | How long one statement may take in the database                                                                                                                                                       |

## E-mails

| Variable                   | Default                             | What it is                                                                                                  |
|----------------------------|-------------------------------------|-------------------------------------------------------------------------------------------------------------|
| `QUARKUS_MAILER_HOST`      | `localhost`                         | The mail server                                                                                             |
| `QUARKUS_MAILER_PORT`      | `587`                               | Its port                                                                                                    |
| `QUARKUS_MAILER_USERNAME`  |                                     | User of the mail server                                                                                     |
| `QUARKUS_MAILER_PASSWORD`  |                                     | Password of the mail server                                                                                 |
| `QUARKUS_MAILER_FROM`      | `<BRAND_NAME> <no-reply@localhost>` | Who sends the e-mails, for example `Example <no-reply@example.com>`                                         |
| `QUARKUS_MAILER_START_TLS` | `REQUIRED`                          | The connection has to be encrypted before anything else happens. `DISABLED` is for a server on your machine |
| `QUARKUS_MAILER_TLS`       | `false`                             | `true` for a server that is encrypted from the start, which is usual on port 465                            |

The e-mails wait in the database, encrypted, while the mail server is out. In development mode nothing is sent: the Dev
UI (`http://localhost:8080/q/dev-ui`) shows them.

## Events

[Events for Other Systems](EVENTS.md) has the whole story.

| Variable                         | Default                                                                             | What it is                                                                                                                                                                                   |
|----------------------------------|-------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `COMMANDS_ENABLED`               | `false`                                                                             | Whether Janus takes [commands](COMMANDS.md) through Kafka                                                                                                                                    |
| `COMMANDS_TOPIC`                 | `janus.commands`                                                                    | Where the commands come from                                                                                                                                                                 |
| `COMMANDS_GROUP`                 | `janus`                                                                             | Consumer group of all instances. The one for the commands that wait has `-retries` at the end                                                                                                |
| `COMMANDS_RETRY_TOPICS`          | `janus.commands.retry_10000,janus.commands.retry_60000,janus.commands.retry_600000` | Where commands [wait for another attempt](COMMANDS.md#when-it-goes-wrong), first in the first one. The number at the end is for how many milliseconds. The names begin with `COMMANDS_TOPIC` |
| `COMMANDS_DEAD_LETTER_TOPIC`     | `janus.commands.dlt`                                                                | Where commands end that nobody could do. The name begins with `COMMANDS_TOPIC`                                                                                                               |
| `EVENTS_ENABLED`                 | `false`                                                                             | Whether other systems are told, through Kafka, about what happens here                                                                                                                       |
| `EVENTS_PERSONAL_DATA`           | `true`                                                                              | Whether the events say the name and the e-mail of the users                                                                                                                                  |
| `EVENTS_USER_ENABLED`            | `true`                                                                              | Whether the events `user.*` are told                                                                                                                                                         |
| `EVENTS_USER_TOPIC`              | `janus.user`                                                                        | Their topic                                                                                                                                                                                  |
| `EVENTS_USER_ROLE_ENABLED`       | `true`                                                                              | Whether the events `user-role.*` are told                                                                                                                                                    |
| `EVENTS_USER_ROLE_TOPIC`         | `janus.user-role`                                                                   | Their topic                                                                                                                                                                                  |
| `EVENTS_ROLE_ENABLED`            | `true`                                                                              | Whether the events `role.*` are told                                                                                                                                                         |
| `EVENTS_ROLE_TOPIC`              | `janus.role`                                                                        | Their topic                                                                                                                                                                                  |
| `EVENTS_ROLE_PERMISSION_ENABLED` | `true`                                                                              | Whether the events `role-permission.*` are told                                                                                                                                              |
| `EVENTS_ROLE_PERMISSION_TOPIC`   | `janus.role-permission`                                                             | Their topic                                                                                                                                                                                  |
| `EVENTS_GROUP_ENABLED`           | `true`                                                                              | Whether the events `group.*` are told                                                                                                                                                        |
| `EVENTS_GROUP_TOPIC`             | `janus.group`                                                                       | Their topic                                                                                                                                                                                  |
| `EVENTS_GROUP_MEMBER_ENABLED`    | `true`                                                                              | Whether the events `group-member.*` are told                                                                                                                                                 |
| `EVENTS_GROUP_MEMBER_TOPIC`      | `janus.group-member`                                                                | Their topic                                                                                                                                                                                  |
| `EVENTS_PERMISSION_ENABLED`      | `true`                                                                              | Whether the events `permission.*` are told                                                                                                                                                   |
| `EVENTS_PERMISSION_TOPIC`        | `janus.permission`                                                                  | Their topic                                                                                                                                                                                  |
| `EVENTS_SESSION_ENABLED`         | `true`                                                                              | Whether the events `session.*` are told                                                                                                                                                      |
| `EVENTS_SESSION_TOPIC`           | `janus.session`                                                                     | Their topic                                                                                                                                                                                  |
| `EVENTS_DEVICE_ENABLED`          | `true`                                                                              | Whether the events `device.*` are told                                                                                                                                                       |
| `EVENTS_DEVICE_TOPIC`            | `janus.device`                                                                      | Their topic                                                                                                                                                                                  |
| `EVENTS_API_KEY_ENABLED`         | `true`                                                                              | Whether the events `api-key.*` are told                                                                                                                                                      |
| `EVENTS_API_KEY_TOPIC`           | `janus.api-key`                                                                     | Their topic                                                                                                                                                                                  |
| `EVENTS_OAUTH_CLIENT_ENABLED`    | `true`                                                                              | Whether the events `oauth-client.*` are told                                                                                                                                                 |
| `EVENTS_OAUTH_CLIENT_TOPIC`      | `janus.oauth-client`                                                                | Their topic                                                                                                                                                                                  |
| `EVENTS_COMMAND_RESULT_ENABLED`  | `true`                                                                              | Whether applications hear what became of their commands                                                                                                                                      |
| `EVENTS_COMMAND_RESULT_TOPIC`    | `janus.command-result`                                                              | Where they hear it                                                                                                                                                                           |
| `EVENTS_SIGNING_KEY_ENABLED`     | `true`                                                                              | Whether the events `signing-key.*` are told                                                                                                                                                  |
| `EVENTS_SIGNING_KEY_TOPIC`       | `janus.signing-key`                                                                 | Their topic                                                                                                                                                                                  |
| `KAFKA_BOOTSTRAP_SERVERS`        | `localhost:9092`                                                                    | The brokers, separated by commas                                                                                                                                                             |

## Data

How long the histories stay. An operator can change all of it [at `/v1/retention`](RETENTION.md), but for the limit of
the logs.

| Variable                    | Default | What it is                                                                                                                          |
|-----------------------------|---------|-------------------------------------------------------------------------------------------------------------------------------------|
| `KEEP_LOGS_AT_LEAST`        | `P184D` | No log goes away before this, and nobody can choose less: the six months of the Brazilian law (Marco Civil da Internet, article 15) |
| `DELETE_OLD_ACCESS_RECORDS` | `true`  | Whether old access records go away. With `false` they stay for ever, as with all the ones below                                     |
| `KEEP_ACCESS_RECORDS_FOR`   | `P185D` | How long to know who logged in, when and from where                                                                                 |
| `DELETE_OLD_AUDIT_LOG`      | `true`  | Whether old records of the [audit log](AUDIT.md) go away                                                                            |
| `KEEP_AUDIT_LOG_FOR`        | `P730D` | How long to know what happened and who did it                                                                                       |
| `DELETE_OLD_REQUEST_LOG`    | `true`  | Whether old requests go away                                                                                                        |
| `KEEP_REQUEST_LOG_FOR`      | `P185D` | How long to know [who asked for what](AUDIT.md#every-request)                                                                       |
| `DELETE_OLD_JOB_RUNS`       | `true`  | Whether old runs of the [jobs](JOBS.md) go away                                                                                     |
| `KEEP_JOB_RUNS_FOR`         | `P90D`  | How long to know when each job ran, and what it did                                                                                 |
| `DELETE_OLD_INBOX`          | `true`  | Whether old commands go away                                                                                                        |
| `KEEP_INBOX_FOR`            | `P30D`  | How long to know which [commands](COMMANDS.md) came through Kafka, so that none is done twice                                       |
| `DELETE_OLD_OUTBOX`         | `true`  | Whether old events go away. The ones that wait never do                                                                             |
| `KEEP_OUTBOX_FOR`           | `P30D`  | How long to know which [events](EVENTS.md) went to Kafka                                                                            |
| `DELETE_OLD_DEAD_LETTERS`   | `true`  | Whether old dead letters go away                                                                                                    |
| `KEEP_DEAD_LETTERS_FOR`     | `P90D`  | How long what [could not be delivered](DEAD_LETTERS.md) waits for an operator                                                       |
| `ERASE_DELETED_USERS_AFTER` | `P30D`  | How long Janus still knows who a deleted user was, unless somebody [asks to be forgotten at once](PERSONAL_DATA.md)                 |

### What could not be delivered

[The guide](DEAD_LETTERS.md#who-gets-to-know) says who gets to know.

| Variable                     | Default | What it is                                                                              |
|------------------------------|---------|-----------------------------------------------------------------------------------------|
| `DEAD_LETTER_WARNINGS`       | `true`  | Whether operators are told when an event, an e-mail or a command could not be delivered |
| `DEAD_LETTER_WARNINGS_EVERY` | `PT1H`  | How long after a warning the next one may come. Until then the letters gather for it    |

### Another system that reaches the users

[Notifications](NOTIFICATIONS.md) has the whole story.

| Variable                    | Default                   | What it is                                                                                     |
|-----------------------------|---------------------------|------------------------------------------------------------------------------------------------|
| `NOTIFY_ENABLED`            | `false`                   | Whether another system reaches the users, through Kafka. Janus sends the e-mails itself if not |
| `NOTIFY_EMAIL_ENABLED`      | `true`                    | Whether the other system gets the e-mails with news                                            |
| `NOTIFY_EMAIL_TOPIC`        | `janus.email.notify`      | Where they go                                                                                  |
| `NOTIFY_EMAIL_LINK_ENABLED` | `true`                    | Whether the other system gets the e-mails whose link lets in whoever has it                    |
| `NOTIFY_EMAIL_LINK_TOPIC`   | `janus.email-link.notify` | Where they go                                                                                  |
| `NOTIFY_SMS_ENABLED`        | `true`                    | Whether the other system gets the text messages                                                |
| `NOTIFY_SMS_TOPIC`          | `janus.sms.notify`        | Where they go                                                                                  |
| `NOTIFY_PUSH_ENABLED`       | `true`                    | Whether the other system gets the push notifications                                           |
| `NOTIFY_PUSH_TOPIC`         | `janus.push.notify`       | Where they go                                                                                  |
| `NOTIFY_IN_APP_ENABLED`     | `true`                    | Whether the other system gets what the applications show inside of them                        |
| `NOTIFY_IN_APP_TOPIC`       | `janus.in-app.notify`     | Where they go                                                                                  |

## Description of the API

| Variable           | Default | What it is                                                                                                                                                        |
|--------------------|---------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `API_DOCS_ENABLED` | `true`  | Whether anybody may read `/docs` (Scalar), `/q/swagger-ui`, `/q/openapi` and `/asyncapi.yaml`, the contract of the [events](EVENTS.md). They tell nothing of data |

## Telemetry

Health and metrics are on port 9000 (`QUARKUS_MANAGEMENT_PORT`), which is only for operators. See
[Observability](../../ops/docs/OBSERVABILITY.md).

| Variable            | Default             | What it is                                                                                  |
|---------------------|---------------------|---------------------------------------------------------------------------------------------|
| `LOG_JSON`          | `false`             | Whether each line of the log is a JSON object, for what collects the logs of the containers |
| `REQUEST_LOG_LINES` | `true`              | Whether the log has a line for each request                                                 |
| `REQUEST_LOG_SAVE`  | `true`              | Whether the database keeps the requests, for `/v1/request-log`                              |
| `REQUEST_LOG_SKIP`  | `/q/,/.well-known/` | How the paths start that neither of them has, because machines ask for them all day         |

Janus tells an OpenTelemetry collector about its traces and logs, when it knows where one is.

| Variable                      | Default | What it is                                                                                 |
|-------------------------------|---------|--------------------------------------------------------------------------------------------|
| `OTEL_EXPORTER_OTLP_ENDPOINT` |         | Where the collector is, such as `http://collector:4317`. Nothing leaves without it         |
| `OTEL_EXPORTER_OTLP_PROTOCOL` | `grpc`  | How the collector wants it: `grpc` or `http/protobuf`                                      |
| `OTEL_EXPORTER_OTLP_HEADERS`  |         | What the collector asks for, such as `authorization=Bearer abc`, separated by commas       |
| `OTEL_RESOURCE_ATTRIBUTES`    |         | What tells this installation from others, such as `deployment.environment.name=production` |
| `OTEL_TRACES_SAMPLER_ARG`     | `1.0`   | Which part of the requests has its trace told, from `0` (none) to `1` (all)                |

Traces never have the values that a request brought: addresses show only the names of their parameters, and queries only
their text. They do say from which IP address and program it came, so the collector keeps personal data.

## Fine tuning

You can live well without these. The variable of a property has its name in capital letters, with `_` in place of
everything else: `janus.security.session.idle-timeout` is `JANUS_SECURITY_SESSION_IDLE_TIMEOUT`. A time is written as
`PT30S` (30 seconds), `PT15M` (15 minutes), `PT12H` (12 hours) or `P7D` (7 days).

### Sessions and tokens

| Property                                       | Default | What it is                                                                                               |
|------------------------------------------------|---------|----------------------------------------------------------------------------------------------------------|
| `janus.security.session.lifetime`              | `P30D`  | How long a session lasts, however much it is used                                                        |
| `janus.security.session.idle-timeout`          | `P7D`   | How long a session lasts without being used, which is how long a refresh token is valid                  |
| `janus.security.session.browser-idle-timeout`  | `PT2H`  | The same for a browser whose user did not ask to stay logged in                                          |
| `janus.security.session.max-per-user`          | `10`    | How many sessions a user may have. One more ends the least used                                          |
| `janus.security.session.reuse-leeway`          | `PT10S` | For how long a refresh token that comes back is taken for an accident of the client, which sent it twice |
| `janus.security.session.recent-login`          | `PT10M` | For how long after a login the user may make sensitive changes without confirming who they are again     |
| `janus.security.token.access-lifetime`         | `PT15M` | How long an access token is valid                                                                        |
| `janus.security.token.audience`                | `janus` | Who the access tokens of the sessions are for                                                            |
| `janus.security.token.clock-skew`              | `PT30S` | How much the clocks of different machines may differ                                                     |
| `janus.security.signing-keys.rotate-every`     | `P90D`  | How long a key signs tokens before another one takes its place                                           |
| `janus.security.signing-keys.publish-ahead`    | `P1D`   | How long a new key is public before it signs                                                             |
| `janus.security.signing-keys.keep-for`         | `P1D`   | How long a key is public after another one took its place: more than any token that it signed            |
| `janus.security.signing-keys.refresh-interval` | `PT1M`  | How often each instance looks for the changes of the others                                              |

### Passwords and second factors

| Property                               | Default | What it is                                                                                       |
|----------------------------------------|---------|--------------------------------------------------------------------------------------------------|
| `janus.security.password.min-length`   | `12`    | How long a password must be                                                                      |
| `janus.security.password.max-length`   | `128`   | How long a password may be. The API takes no more than 128 characters in any case                |
| `janus.security.password.min-strength` | `3`     | How hard to guess it must be, from 0 (anything goes) to 4 (safe even when somebody has the hash) |
| `janus.security.password.history`      | `5`     | How many of the last passwords cannot be used again, the current one included                    |
| `janus.security.argon2.iterations`     | `2`     | The cost of Argon2id. More is safer, and slower                                                  |
| `janus.security.argon2.memory-kb`      | `65536` | The memory that each password takes while it is verified                                         |
| `janus.security.argon2.parallelism`    | `1`     | The threads that each password takes while it is verified                                        |
| `janus.security.argon2.patience`       | `PT5S`  | How long a login waits for its turn when many passwords are hashed at the same time              |
| `janus.security.mfa.recovery-codes`    | `10`    | How many recovery codes a user gets                                                              |
| `janus.security.passkey.timeout`       | `PT5M`  | How long the user has to answer the browser                                                      |
| `janus.security.passkey.max-per-user`  | `20`    | How many passkeys a user may have                                                                |

### API keys

| Property                                  | Default | What it is                                                           |
|-------------------------------------------|---------|----------------------------------------------------------------------|
| `janus.security.api-key.default-lifetime` | `P90D`  | How long an API key works when its owner does not choose             |
| `janus.security.api-key.max-lifetime`     | `P365D` | The longest that the owner may choose                                |
| `janus.security.api-key.max-per-user`     | `25`    | How many API keys that work a user may have                          |
| `janus.security.api-key.warn-ahead`       | `P7D`   | How long before an API key expires its owner gets an e-mail about it |

### Applications

| Property                                    | Default | What it is                                                                                                                            |
|---------------------------------------------|---------|---------------------------------------------------------------------------------------------------------------------------------------|
| `janus.security.oauth.offline-lifetime`     | `P180D` | How long an application goes on without the user (`offline_access`), however much it is used. After that the user logs in again       |
| `janus.security.oauth.offline-idle-timeout` | `P30D`  | How long it goes on when it does not ask for new tokens                                                                               |
| `janus.security.oauth.reuse-leeway`         | `PT30S` | For how long an application may use a refresh token again, because the answer got lost. Later, that ends the login of the application |

### Requests

| Property                           | Default | What it is                                        |
|------------------------------------|---------|---------------------------------------------------|
| `janus.rate-limits.address.window` | `PT1M`  | The time in which `RATE_LIMIT_PER_ADDRESS` counts |
| `janus.rate-limits.sign-in.window` | `PT1M`  | The time in which `RATE_LIMIT_SIGN_IN` counts     |
| `janus.rate-limits.caller.window`  | `PT1M`  | The time in which `RATE_LIMIT_PER_CALLER` counts  |

### Starting and stopping

| Variable           | Default | What it is                                                                                     |
|--------------------|---------|------------------------------------------------------------------------------------------------|
| `SHUTDOWN_DELAY`   | `5S`    | Outside development and tests: how long Janus still takes requests after it said that it stops |
| `SHUTDOWN_TIMEOUT` | `30S`   | Outside development and tests: how long the requests that it already has may take after that   |

### Other systems

| Property                 | Default | What it is                                                            |
|--------------------------|---------|-----------------------------------------------------------------------|
| `janus.outbound.timeout` | `PT10S` | How long a request to an application or to another service may take   |
| `janus.outbound.pause`   | `PT30S` | How long Janus does not ask a system that did not work the last times |

### Limits for who guesses

| Property                                     | Default | What it is                                                                                            |
|----------------------------------------------|---------|-------------------------------------------------------------------------------------------------------|
| `janus.security.login.account.free-attempts` | `5`     | Wrong passwords of one account before the first wait. The right one forgets them                      |
| `janus.security.login.account.first-delay`   | `PT30S` | The first wait. Each one after it is twice as long                                                    |
| `janus.security.login.account.max-delay`     | `PT15M` | The longest wait                                                                                      |
| `janus.security.login.account.forget-after`  | `P1D`   | How long after the last mistake they do not count anymore                                             |
| `janus.security.login.address.limit`         | `20`    | Attempts that fail from one address, whatever the accounts, in the window                             |
| `janus.security.login.address.window`        | `PT15M` | The window of the attempts of one address                                                             |
| `janus.security.login.second-factor-timeout` | `PT5M`  | How long after the password the user may give the second factor                                       |
| `janus.security.mfa.codes.free-attempts`     | `5`     | Wrong codes of one user before the first wait. The right one forgets them                             |
| `janus.security.mfa.codes.first-delay`       | `PT30S` | The first wait. Each one after it is twice as long                                                    |
| `janus.security.mfa.codes.max-delay`         | `PT1H`  | The longest wait. A code has six digits only: whoever knows the password must need years to guess one |
| `janus.security.mfa.codes.forget-after`      | `P1D`   | How long after the last mistake they do not count anymore                                             |

### Unusual logins

| Property                                       | Default | What it is                                                          |
|------------------------------------------------|---------|---------------------------------------------------------------------|
| `janus.security.unusual-login.memory`          | `P90D`  | For how long Janus knows a place and a program after their last use |
| `janus.security.unusual-login.failures`        | `5`     | How many wrong passwords or codes in a row make a login suspicious  |
| `janus.security.unusual-login.failures-within` | `PT1H`  | How long before the login they count                                |

### Personal data

| Property                            | Default | What it is                                                                              |
|-------------------------------------|---------|-----------------------------------------------------------------------------------------|
| `janus.personal-data.rows-per-copy` | `10000` | How many rows of each kind a [copy](PERSONAL_DATA.md#a-copy) has at most, the last ones |

### Links by e-mail

| Property                              | Default | What it is                                                               |
|---------------------------------------|---------|--------------------------------------------------------------------------|
| `janus.links.reset-password-lifetime` | `PT30M` | How long the user may choose another password with a link                |
| `janus.links.invitation-lifetime`     | `P7D`   | How long a new user may choose the first password with a link            |
| `janus.links.confirm-email-lifetime`  | `P1D`   | How long the user may confirm an e-mail with a link                      |
| `janus.links.max-per-hour`            | `5`     | Links that one user gets in an hour                                      |
| `janus.links.address.limit`           | `20`    | Links that one address may ask for, whatever the accounts, in the window |
| `janus.links.address.window`          | `PT15M` | The window of the links that one address asks for                        |

### Others

| Property                                  | Default | What it is                                                                                                                                                                                                   |
|-------------------------------------------|---------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `janus.registration.default-role`         | `user`  | Slug of the role of every new user. Empty for none                                                                                                                                                           |
| `janus.idempotency.retention`             | `PT24H` | How long the answer to a request is kept for its repetitions                                                                                                                                                 |
| `janus.idempotency.timeout`               | `PT1M`  | How long a request may run before its key is given to a repetition                                                                                                                                           |
| `janus.security.encryption.previous-keys` |         | Keys that `JANUS_ENCRYPTION_KEY` had before, separated by commas. They only read what they encrypted and check what they signed, so keep them for as long as it may exist, such as [the audit log](AUDIT.md) |

The roles and permissions of a new installation are in the section `janus.bootstrap` of
`src/main/resources/application.yaml`.
