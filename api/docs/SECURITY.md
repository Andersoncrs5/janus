# Security

Janus keeps the accounts of other applications, so whoever gets into it gets into all of them. This guide says how to
report a problem, what protects the accounts and which test proves it, and what is left to who runs it.

Nobody outside of this project has tested it yet. Have that done before it keeps the accounts of real people.

## Report a problem

Please do not write about it in public before there is a correction: no issue, no pull request, no discussion.

1. Open the **Security** tab of the repository and choose **Report a vulnerability**. Only the maintainers see it.
2. Say which version or commit it is, what somebody can do with it, and how to see it happen. Leave out real passwords,
   tokens and data of people.
3. Did a password or a key get out? Replace it first, and write afterwards.

There is no release yet, so corrections go into the default branch. There is no promise about how fast that happens.

## What protects against what

The first column follows the [OWASP Top 10](https://owasp.org/Top10/) of 2025. The tests of the last one fail when
somebody takes the protection away, and the ones in bold find new endpoints, tables and pages by themselves.

| Risk                                  | What Janus does                                                                                                                                                                                                                      | Tests                                                                                                                                   |
|---------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------|
| Broken access control (RBAC)          | An endpoint is closed until it says who may use it. The roles and permissions come from the database with each request, a permission that denies wins, and nobody gives more than they have                                          | **`EndpointAccessTest`**, `UserAccessTest`, `OperatorLimitsTest`                                                                        |
| Pages of other sites (CORS, CSRF)     | Only the sites in `FRONT_URL` may call the API, each by its name: a star or a pattern stops the start. The API takes no cookies, and the pages of Janus take no form that comes from another site                                    | `HttpHardeningTest`, `FrontEndsTest`, `BrowserApplicationsTest`, **`EndpointAccessTest`**                                               |
| Security misconfiguration             | It does not start without its key and its first password, or with an address that makes no sense. Health and metrics have a port of their own. An error never says what is inside                                                    | `PublicAddressTest`, `EncryptionKeysTest`, `OperatorEndpointsTest`, `GlobalExceptionHandlerTest`                                        |
| Software supply chain failures        | Every build looks for known problems in the libraries and in the image, for secrets in the code and for mistakes in the workflows. Actions and images have a fixed digest, and a release has a signature and a list of what is in it | The workflows [`ci`](../../.github/workflows/ci.yml) and [`security`](../../.github/workflows/security.yml)                             |
| Cryptographic failures                | Argon2id for passwords, AES-256-GCM for what Janus has to read again, SHA-256 for tokens that only it made, RS256 for what others check. The keys can be replaced without a pause                                                    | **`SecretsTest`**, `AesGcmSecretCipherAdapterTest`, `Argon2PasswordEncoderAdapterTest`                                                  |
| Injection (SQL)                       | A statement only has names that are in the code. What comes from outside is always a value next to it, also in filters, and only the columns of an enum can sort a list                                                              | **`UntrustedTextTest`**, `SortOrderTest`                                                                                                |
| Injection (pages, XSS)                | The API only answers JSON. The pages escape everything, and their Content-Security-Policy runs no code but the one that Janus wrote. Links that people typed only go to web pages                                                    | **`TemplatesTest`**, `PagesTest`, `ClientRulesTest`, `HttpHardeningTest`                                                                |
| Input that does not belong there      | Every field has a type, a limit and a rule for its signs. Unknown fields and parameters are refused                                                                                                                                  | **`EveryInputTest`**, **`FiltersTest`**, `StrictJsonTest` ([guide](VALIDATION.md))                                                      |
| Authentication failures               | Waits after wrong passwords, limits by address and by account, second factors, passkeys, sessions that end, and a recent login for what is sensitive                                                                                 | `PasswordGuessingTest`, `SecondFactorLoginTest`, **`EndpointAccessTest`**                                                               |
| Software and data integrity failures  | The records of the audit log are signed and chained. Every change looks at the version of the row that it changes                                                                                                                    | `ChainedRecordTest`, `ConcurrentChangesTest`, `ArchitectureTest`                                                                        |
| Logging and alerting failures         | Every change and every refusal has a record that says who and what. No secret goes into the log, and what another system answers cannot write a line of its own there. Alerts tell when somebody seems to attack                     | **`SecretsTest`**, `TellAuditStoriesUseCaseTest`, `TextsTest`, the tests of the [alerts](../../ops/docs/OBSERVABILITY.md#hear-about-it) |
| Mishandling of exceptional conditions | A failed step takes back the whole change. When Redis, Kafka or the mail server is out, Janus goes on with less, and never with fewer checks                                                                                         | `ResultTransactionInterceptorTest`, `SharedLimitsTest`, `OutboundHttpTest` ([guide](RESILIENCE.md))                                     |

## How it protects the accounts

- **Password hashing:** password credentials are processed with Argon2id. The current configuration uses 2 iterations,
  65,536 KiB of memory, and parallelism of 1. These values should be benchmarked and reviewed against the deployment's
  threat model and hardware. When they go up, the password of each user gets a new hash the next time they log in.
- **Weak passwords:** a password has at least 12 characters and is hard to guess, which is measured instead of asking
  for some kinds of characters. The names and the e-mail of the user do not count, and the last 5 passwords cannot be
  used again. The numbers are in `janus.security.password`.
- **Access tokens:** they are signed with RS256 by keys that the application creates, stores encrypted and replaces
  every 90 days. The verification checks the algorithm, the key, the kind of token, the issuer, the audience and the
  dates, and that the session is still open, so a logout or the end of an account works at once.
- **Authorization:** every endpoint declares who may use it and is closed otherwise. The permissions are read from the
  database on each request, so changes to roles and permissions work at once.
- **Guessing passwords:** five mistakes with an account make the next attempt wait 30 seconds, and each one after it
  twice as long, up to 15 minutes. Twenty mistakes from one address in 15 minutes block it until the end of that time;
  an IPv6 address counts as its /64 network. An attempt counts before it is made, so many at the same time do not get
  through. Accounts that do not exist behave the same way and take the same time, so the answers do not tell who has an
  account. The numbers are in `janus.security.login`. Somebody can keep an account waiting on purpose, but that does not
  touch the sessions that are open.
- **Forgotten passwords:** a link to choose another password goes to the e-mail of the account. It works once, for 30
  minutes, and only the hash of its token is stored. Whoever asks hears the same, and as fast, whether or not there is
  an account, and a user gets five links an hour at most. The new password ends all the sessions and all the links, and
  does not log in by itself: who has a second factor still needs it.
- **Accounts of somebody else:** anybody can open an account with an e-mail that is not theirs, and leave there a
  passkey or a login at another system to come back later. So when the first proof that the mailbox belongs to somebody
  is a link to choose the password, everything that let people in before goes away: the passkeys, the second factor, the
  logins at other systems, the API keys, the sessions and the access of applications.
- **Invitations:** an operator creates a user without a password, which nobody but the user has to know: the user
  chooses it with a link that works once, for 7 days.
- **Confirmed e-mails:** a new user gets a link that works for a day, and `isEmailVerified` tells whether they used it.
  With `REQUIRE_VERIFIED_EMAIL=true` nobody logs in before that. An account only gets another e-mail when somebody uses
  the link that goes to the new address, and then the old address hears about it. The e-mails never repeat what somebody
  typed, such as a name: anybody can register the address of somebody else.
- **Logins at other systems:** an account is never given to who has the same e-mail at Google or anywhere else. Only its
  user can add such a login, after a recent one. The way there and back works once, for 10 minutes, in the browser where
  it began, and Janus checks the signature, the issuer, the audience and the nonce of each ID token
  ([guide](SOCIAL_LOGIN.md)).
- **Security notices:** who confirmed the e-mail gets a message when the password changes, when a second factor, a
  passkey or a login at another system comes or goes, when there is a new API key, when somebody uses a recovery code,
  and when a session ends because it seems to be copied. [Notifications](NOTIFICATIONS.md#the-templates) lists them.
- **Unusual logins:** Janus compares each login with the sessions of the last 90 days. The user hears about one from
  another part of the network or with another browser. Both at once, or five wrong passwords or codes right before, are
  suspicious: that message is urgent, and may go by SMS too. The message says the browser in words of Janus, never in
  those of the program, which could be a message of who got in. No other system is asked where an address is.
- **Operators who act as a user:** it needs a permission of its own and a reason, lasts fifteen minutes, and does not
  open passwords, second factors, keys or anything else about how the user gets in. The records have the operator and
  not the user, who gets a message ([guide](IMPERSONATION.md)).
- **Personal data:** the users get a copy of what Janus knows about them, and have it erased, without an operator. Janus
  forgets a deleted account after thirty days by itself ([guide](PERSONAL_DATA.md)).
- **Sessions:** a user sees where they are logged in and can end each session. A session lasts 30 days at most, and 7
  days without use. A browser keeps it in a cookie that no script can read and that changes with each login, and forgets
  it when it closes or after two hours without use, unless the user asks to stay logged in.
- **Second factor:** a user may add an authenticator app (RFC 6238), whose secret is stored encrypted. After that the
  right password only gives a token that waits five minutes for a code. Each code works once, and five wrong ones make
  the next wait 30 seconds, and longer each time, up to an hour. Ten recovery codes, stored as hashes, replace the app
  when it is lost, and an operator with `mfa:reset` can remove it. The roles in `MFA_REQUIRED_ROLES` only work after a
  login with a second factor: until then the user can do no more than add an app.
- **Devices:** Janus knows a device by a random token that it gave to it, and only keeps the hash. A user may trust a
  device, which then needs no second factor for 30 days. That takes a recent login with the second factor, sends an
  e-mail, ends when the password changes, and does not count as a second factor for the roles and the changes that need
  one. A token that comes from another program or from a device that was thrown out makes the device suspicious, and the
  user gets an urgent notice ([guide](DEVICES.md)).
- **Passkeys:** a user may log in with a passkey (WebAuthn) instead of the password. Janus only keeps the public key,
  the browser only offers it to the domain it was made for, and the device has to recognize the user, so it is worth two
  factors. Each challenge works once, for five minutes. The login does not ask for an e-mail, so it does not tell who
  has an account. All the passkeys stop working if `PASSKEY_DOMAIN` changes. The [guide](PASSKEYS.md) has the other
  decisions.
- **API keys:** a program acts for the operator who created its key, with the permissions that both have at that moment.
  Janus only keeps the hash of a key. It works for the time that its owner chose, a year at most, and only from the
  networks that they chose, if any. It never deals with what is of a person, such as the password or the sessions, and
  it cannot create other keys or give permissions that it does not have. The owner gets an e-mail when a key appears and
  before it expires. All the keys start with `janus_`, so the tools that look for secrets in code find them. The
  [guide](API_KEYS.md) says what to do when somebody else gets one.
- **Applications (OAuth):** an application registers exactly where a browser may return to after a login, with HTTPS or
  a scheme that only it has, and nobody gets the id of an application that is gone. Its secret starts with
  `janus_client_` and only the hash is stored. It may have two at a time, so a new one takes the place of the old one
  without stopping it. An application may do what its scopes say, so operators only create or change the ones that can
  do no more than them. Its token lasts 15 minutes, is for one API only, and never counts as the login of a user. In the
  API of Janus the token does only what the application still may, and stops with the secret that the application got it
  with.
- **Logins of applications (OpenID Connect):** users log in on the pages of Janus, so an application never sees their
  password. The browser only returns to an address that the application registered, letter by letter. It brings a code
  that works once, for a minute, and only for who started the login (PKCE) and has the secret of the application. When
  somebody shows a code twice, everything that it gave ends. The user decides what an application of somebody else may
  know and do, and never gives more than they may do themselves. The tokens say which application they are of, so the
  API of Janus never takes one for the user, and Janus stops answering for them when the user logs out. An application
  goes on without the user only when they allowed it (`offline_access`), for 180 days at most, and until they change
  their password. An API that has to know whether a token is still good asks Janus, which only answers who the token is
  of or for.
- **Access of applications:** at `/account/applications` users see which applications may use their account, what each
  one may have and when it was last there, and take the access away. Operators with `connected-applications:revoke` do
  it for them. All the tokens of the application for that user end at once.
- **Logout everywhere:** an application sends its users to `/oauth2/logout` to log them out of Janus. Without the ID
  token of that login Janus asks the user first, so no page can log somebody out without them. When a login ends in any
  way, Janus tells it with a signed token to the applications that registered an address for that (OpenID Connect
  Back-Channel Logout), and tries for a day when one does not answer. A login that ends by itself, because nobody used
  it, tells nothing.
- **Applications in a browser:** the pages of any site may read what describes Janus to applications and use the
  endpoints for tokens (CORS), because none of them looks at cookies: who uses them has to show a code with its PKCE
  verifier, or a token. The API of Janus itself only answers the sites in `FRONT_URL`.
- **Sensitive changes:** what somebody could do with a device that was left open, such as deleting the account, needs a
  login of the last 10 minutes. So does what lets an operator into the account of somebody else, creating or changing an
  application, and revoking a signing key. After that the answer is a 401 with `insufficient_user_authentication` (RFC
  9470), and `POST /v1/auth/step-up` asks for the password, and for a code from who has a second factor, and lets the
  user go on in the same session. A passkey works there too, at `/v1/auth/step-up/passkey`.
- **Refresh tokens:** only their SHA-256 is stored. Each one works once, and one that comes back later ends the session,
  or what the application got from the user when it is one of an application.
- **Audit log:** every change has a record of who did it, when and from where, written in the same transaction, and so
  has every refused login and every request that a user may not do. The records are signed and each one has the hash of
  the one before, so who changes the database leaves a trace, which a job looks for every night. They stay for two years
  (`KEEP_AUDIT_LOG_FOR`) and never have passwords, tokens, names or e-mails. The [guide](AUDIT.md) says what to keep
  somewhere else, and what to do when there is a problem.
- **Old records:** every night the application deletes the expired tokens, challenges and answers to repeated requests.
  The sessions, API keys and login attempts, which say who got in, when and from where, go 185 days later
  (`KEEP_ACCESS_RECORDS_FOR`).
- **Browsers:** only the pages of the sites in `FRONT_URL` may call the API, and never with cookies. The answers cannot
  be framed, run, guessed to be something else or, under `/v1`, kept in a cache.
- **Pages:** the pages of Janus run no code but the script for the passkeys, which is part of Janus, and use no file of
  anybody else (Content-Security-Policy). They only send what people type to Janus, and take nothing from the pages of
  other sites. A link that comes by e-mail changes nothing until the user clicks a button, because some mail servers
  open the links.
- **Large requests:** a body has at most 1 MB.
- **Idempotency:** a request that changes something carries an `Idempotency-Key`. It runs once, and its repetitions get
  the first answer, which is kept encrypted for a day.
- **Database:** every statement goes through one class, which only takes its values apart from its text. The user of the
  application needs no right to change tables when the migrations have one of their own
  ([settings](CONFIGURATION.md)).
- **Log:** it has no passwords, tokens or links, nor what the database says about the values of a row. What a mail
  server or another system answers goes there in one line, without control characters and without the first half of
  the e-mails in it.

## What looks for holes

GitHub runs these on every change of the main branches, on every pull request for them and every Monday, because a
library that is good today may not be tomorrow. ZAP needs longer, and only runs on Saturdays. All of them are free, and
what they find is in the tab "Security" of the repository.

| What                                                                          | Looks at                                                | On your machine                                                                                             |
|-------------------------------------------------------------------------------|---------------------------------------------------------|-------------------------------------------------------------------------------------------------------------|
| [OWASP Dependency-Check](https://dependency-check.github.io/DependencyCheck/) | The libraries, in the database of the NVD               | `ops/cicd/dependency-check.sh`, after `./mvnw package -DskipTests` in `api`                                 |
| [Trivy](https://trivy.dev)                                                    | The libraries, in the database of GitHub and others     | `ops/cicd/trivy.sh libraries`, after the same                                                               |
| Trivy                                                                         | The image, with the system in it                        | `ops/cicd/trivy.sh image janus:local`, after `docker build -t janus:local -f ops/docker/api/Dockerfile api` |
| Trivy                                                                         | Dockerfiles, Compose files, packages of Node.js         | `ops/cicd/trivy.sh files`                                                                                   |
| [Gitleaks](https://gitleaks.io)                                               | Passwords and keys in every commit there ever was       | `ops/cicd/gitleaks.sh`                                                                                      |
| [CodeQL](https://codeql.github.com)                                           | The code, in Java, JavaScript, Python and the workflows |                                                                                                             |
| [OWASP ZAP](https://www.zaproxy.org)                                          | A running Janus, which it attacks                       | `ops/cicd/zap.sh`, as in [Testing](TESTING.md#what-a-real-one-does)                                         |
| Find Security Bugs                                                            | The code in Java                                        | `./mvnw verify -Pquality -DskipTests`                                                                       |
| [zizmor](https://docs.zizmor.sh)                                              | The workflows                                           | `pipx run zizmor --persona=pedantic .github`                                                                |
| Dependency review                                                             | What a pull request adds                                |                                                                                                             |
| [OpenSSF Scorecard](https://scorecard.dev)                                    | How the repository is looked after                      |                                                                                                             |

A vulnerability of 7 or more out of 10 stops the change, and with Trivy a serious one that has a fix. When a tool takes
a library for something else, say so in `config/dependency-check.xml`, with the reason.

## Before other people use it

What Janus cannot do for itself:

- [ ] `JANUS_ISSUER` is the public address, with HTTPS. Something in front of Janus ends the TLS, and its address is in
  `TRUSTED_PROXIES`. The headers of anybody else about where a request comes from do not count.
- [ ] `JANUS_ENCRYPTION_KEY`, the password of the first operator and the ones of the database, of Redis and of Kafka
  come from a secret manager, and none of them was in a repository.
- [ ] The way to the database is encrypted, and Janus knows who answers: add
  `?sslmode=verify-full&sslrootcert=/path/to/ca.crt` to `QUARKUS_DATASOURCE_JDBC_URL`, and use `rediss://` for Redis.
- [ ] Nobody outside reaches the port 9000, which has the health and the metrics, nor the ones of the database, Redis
  and Kafka.
- [ ] `FRONT_URL` only has the sites that need the API.
- [ ] Operators have a second factor (`MFA_REQUIRED_ROLES`), and each of them only the permissions for their work.
  `audit:read`, `audit:export` and `request-log:read` show personal data.
- [ ] The log goes to another place, which who administers the database cannot change. It has what proves, every night,
  that nobody wrote another [audit log](AUDIT.md).
- [ ] There is a backup, somebody has tried to use it, and it is as well protected as the database.
- [ ] Somebody hears about the [alerts](../../ops/docs/OBSERVABILITY.md#hear-about-it).
- [ ] The time that [records](RETENTION.md) and [personal data](PERSONAL_DATA.md) stay is right for your country.
- [ ] Somebody from outside of the project tested it.
