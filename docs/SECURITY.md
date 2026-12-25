# Security Policy

## Project Status

Janus is an identity and access management (IAM) project under active development. The controls described below reflect
the code reviewed in the repository and should not be interpreted as a security certification or a statement that the
system is production-ready.

**Do not use the current development configuration to protect production identities or sensitive data until the
production-hardening items in this document have been addressed and tested.**

## Supported Versions

No stable release or formal support window is currently defined. Security reports should target the latest commit on the
repository's default branch. If versioned releases are introduced, this section should be updated with their support
status.

## Reporting a Vulnerability

Please do not disclose exploitable security issues in a public issue, pull request, discussion, or social media post
before the maintainers have had an opportunity to investigate.

1. Open the repository's **Security** tab and use **Report a vulnerability** / private vulnerability reporting if that
   feature is enabled.
2. If private reporting is unavailable, contact the repository maintainer privately through an established private
   channel before publishing technical details.
3. Include the affected commit or version, impact, prerequisites, and a concise reproduction procedure. Redact
   credentials, tokens, personal data, and production information.

Please report suspected credential exposure immediately and rotate the affected credential rather than waiting for a
response. No response-time SLA is currently defined.

## Existing Security Controls

The current code includes the following controls; each should be validated with automated tests before relying on it in
a deployment:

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

## Required Hardening Before Production

The reviewed development branch contains security-sensitive configuration and implementation gaps. Treat the following
as release blockers unless they are resolved or a documented, tested mitigation is in place.

### 1. Put the API behind HTTPS

- Require HTTPS for all public traffic; if TLS terminates at a proxy, secure the proxy-to-application path and put its
  address in `TRUSTED_PROXIES`. Forwarded headers from any other address are ignored.
- Do not expose management, health, metrics, or administrative endpoints publicly unless they are intentionally
  protected.
- Apply timeouts and rate limits at the edge as appropriate.

### 2. Verify authorization and error handling

- Test that every sensitive endpoint denies anonymous requests and users without the exact required permission.
- Ensure privileged roles, permission management, impersonation, API-key operations, and audit access follow least
  privilege.
- Avoid returning parser, database, or internal exception details to clients. Keep detailed diagnostics in
  access-controlled logs with secrets and personal data redacted.

### 3. Protect the logs

- Send the log of the application to another place, which who administers the database cannot change. It has what
  proves, every night, that nobody wrote another audit log.
- IP addresses, user agents and the reasons of refused logins are personal data. Only give `audit:read` and
  `audit:export` to who needs them, and choose how long to keep them (`KEEP_AUDIT_LOG_FOR`, `KEEP_ACCESS_RECORDS_FOR`).
- Never log passwords, tokens, private keys or authorization headers, neither here nor in the proxy.

### 4. Test and maintain the security boundary

Before release, include automated tests for at least:

- Missing, malformed, expired, incorrectly signed, and wrong-issuer JWTs.
- Authentication and authorization failures, including cross-user access and privilege escalation.
- Spoofed forwarding headers and database failure behavior.
- Idempotency-key reuse and concurrent duplicate requests.

Run dependency and secret scanning in CI, keep Quarkus and dependencies patched, review security advisories, and avoid
disabling TLS or certificate verification to make local development work.

## Deployment Checklist

Before exposing a deployment to untrusted clients, confirm all of the following:

- [ ] All bootstrap and database credentials are supplied securely outside source control and have been rotated from
  development defaults.
- [ ] `JANUS_ISSUER` is the public HTTPS address and `JANUS_ENCRYPTION_KEY` comes from a secret manager.
- [ ] HTTPS, trusted proxy handling, CORS allowlists, and edge-level rate limits are configured.
- [ ] Administrative endpoints and sensitive permissions follow least privilege.
- [ ] Logs, audit data, backups, and telemetry do not expose credentials or unnecessary personal information.
- [ ] Automated security tests and dependency/secret scans pass for the release commit.

## Scope

This file documents the project's security-reporting process and security concerns identified during code review. It is
not a complete penetration test, formal threat model, or guarantee that all vulnerabilities have been found.
