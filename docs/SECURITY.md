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
  threat model and hardware.
- **Access tokens:** they are signed with RS256 by keys that the application creates, stores encrypted and rotates. The
  verification checks the algorithm, the key, the kind of token, the issuer, the audience and the dates, and that the
  session is still open, so a logout or the end of an account works at once.
- **Authorization:** every endpoint declares who may use it and is closed otherwise. The permissions are read from the
  database on each request, so changes to roles and permissions work at once.
- **Login-attempt tracking:** failed and successful login attempts are recorded. The current login use case checks a
  threshold of three failed attempts within a 15-minute window for the supplied IP address and user account. This is not
  a substitute for edge-level rate limiting, and its behavior must be validated under concurrency and database failures.
- **Refresh tokens:** only their SHA-256 is stored.
- **Idempotency:** a request that changes something carries an `Idempotency-Key`. It runs once, and its repetitions get
  the first answer, which is kept encrypted for a day.

## Required Hardening Before Production

The reviewed development branch contains security-sensitive configuration and implementation gaps. Treat the following
as release blockers unless they are resolved or a documented, tested mitigation is in place.

### 1. Tighten production HTTP and CORS configuration

The current CORS configuration allows all request headers while the allowed origin is configurable. Set explicit
production origins, methods, and headers according to the frontend and client requirements. Do not use wildcard origins
with credentialed requests.

- Require HTTPS for all public traffic; if TLS terminates at a proxy, secure the proxy-to-application path and configure
  forwarded headers deliberately.
- Do not expose management, health, metrics, or administrative endpoints publicly unless they are intentionally
  protected.
- Apply request-size limits, timeouts, and rate limits at the edge as appropriate.

### 2. Verify authorization and error handling

- Test that every sensitive endpoint denies anonymous requests and users without the exact required permission.
- Ensure privileged roles, permission management, impersonation, API-key operations, and audit access follow least
  privilege.
- Avoid returning parser, database, or internal exception details to clients. Keep detailed diagnostics in
  access-controlled logs with secrets and personal data redacted.
- Confirm that changes to a user's roles and permissions are handled correctly while JWTs remain valid.

### 3. Protect audit and login telemetry

IP addresses, user-agent strings, email addresses, and login-attempt reasons may be personal or security-sensitive data.
Define access controls, retention periods, and redaction rules for logs and audit records. Never log raw passwords,
access tokens, refresh tokens, private keys, or authorization headers.

### 4. Test and maintain the security boundary

Before release, include automated tests for at least:

- Missing, malformed, expired, incorrectly signed, and wrong-issuer JWTs.
- Authentication and authorization failures, including cross-user access and privilege escalation.
- Brute-force protection, spoofed forwarding headers, concurrent login attempts, and database failure behavior.
- Refresh-token digest lookup, expiry, rotation, replay, and revocation.
- Logout and permission changes while previously issued access tokens remain unexpired.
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
