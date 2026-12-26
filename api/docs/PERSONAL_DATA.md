# Personal Data

People may ask what a system knows about them, and ask it to forget them. In Brazil it is the LGPD (law 13.709, articles
16 and 18), in the European Union the GDPR (articles 15, 17 and 20). Janus answers both, by itself, for everything that
it keeps.

|                         | The user                                                    | An operator                                     |
|-------------------------|-------------------------------------------------------------|-------------------------------------------------|
| Get a copy              | `GET /v1/user/me/data`, or the page `/account/data`         | `GET /v1/user/{id}/data`, with `users:export`   |
| Be forgotten, now       | `DELETE /v1/user/me/data`, or the same page                 | `DELETE /v1/user/{id}/data`, with `users:erase` |
| Close the account first | `DELETE /v1/user`. Janus forgets the user after thirty days | `DELETE /v1/user/{id}`, with `users:delete`     |

All of them need a login of the last ten minutes, and no operator can do it to somebody who may do more than them. The
[audit log](AUDIT.md) says who did it. The user hears about each copy, because somebody who got into an account would
take one too.

## A copy

```json
{
  "data": {
    "userId": "9b2e3a52-0d2f-4a8e-9d52-3f0a1c7b6e21",
    "copiedAt": "2030-01-01T10:00:00Z",
    "data": {
      "account": [{"createdAt": "2029-03-02T08:11:00+00:00", "email": "ana@example.com", "username": "ana"}],
      "sessions": [{"createdAt": "2030-01-01T09:58:00+00:00", "ipAddress": "203.0.113.9", "userAgent": "Mozilla/5.0…"}],
      "apiKeys": []
    },
    "incomplete": []
  },
  "message": "Here is your copy!"
}
```

A copy never has a password, a code or a key, nor the digest of one: they are of no use for the user, and of much use
for a thief. It has the last ten thousand rows of each kind, and `incomplete` names the kinds that have more. All that
happened to the account is at `GET /v1/audit-log/me`, page by page.

## What Janus keeps, and what is left of it

| Table                   | In a copy             | When Janus forgets the user                                     |
|-------------------------|-----------------------|-----------------------------------------------------------------|
| `users`                 | `account`             | Changes                                                         |
| `user_credentials`      |                       | Goes away                                                       |
| `user_password_history` | `passwords`           | Goes away                                                       |
| `user_roles`            | `roles`               | Goes away                                                       |
| `group_members`         | `groups`              | Goes away                                                       |
| `scim_users`            | `provisioning`        | Goes away                                                       |
| `email_links`           | `emailLinks`          | Goes away                                                       |
| `mfa_factors`           | `secondFactors`       | Goes away                                                       |
| `mfa_recovery_codes`    | `recoveryCodes`       | Goes away                                                       |
| `passkeys`              | `passkeys`            | Goes away                                                       |
| `passkey_challenges`    |                       | Goes away                                                       |
| `social_logins`         | `socialLogins`        | Goes away                                                       |
| `social_visits`         |                       | Goes away                                                       |
| `api_keys`              | `apiKeys`             | Goes away                                                       |
| `oauth_consents`        | `allowedApplications` | Goes away                                                       |
| `oauth_grants`          | `applicationLogins`   | Goes away                                                       |
| `oauth_codes`           |                       | Goes away                                                       |
| `oauth_logout_notices`  |                       | Stays: the applications still have to hear that the user is out |
| `browser_sessions`      |                       | Goes away                                                       |
| `login_challenges`      |                       | Goes away                                                       |
| `refresh_tokens`        |                       | Goes away                                                       |
| `sessions`              | `sessions`            | Stays: who logged in, when and from where                       |
| `devices`               | `devices`             | Goes away                                                       |
| `login_attempts`        | `loginAttempts`       | Changes                                                         |
| `request_records`       | `requests`            | Stays: who asked for what                                       |
| `audit_logs`            | `activity`            | Stays: what happened, without names                             |
| `idempotency_keys`      |                       | Stays: the answers of the last day, encrypted                   |
| `outbox`                |                       | Goes away                                                       |
| `dead_letters`          |                       | Goes away                                                       |

- **What changes** loses the person. The account becomes `erased-<id>@erased.invalid`, without a username or a name, and
  the login attempts lose the e-mail. The e-mail and the username are free for somebody else.
- **What stays** has only the id of the user, and nothing says whose id it was. The access records, with the address and
  the program, stay for as long as [you say](RETENTION.md): six months and a bit, because the Marco
  Civil da Internet (law 12.965, article 15) wants six, and the LGPD lets a system keep what a law wants it to keep. The
  row of the account goes away with the last of them.
- **The audit log** is a chain, where each record proves the one before. That is why it never had names or e-mails: to
  take one out would break the proof. Tell your operators the same: the reason that they give when they [act as a
  user](IMPERSONATION.md) stays there, so the number of a ticket is better than a story. It ends after
  `KEEP_AUDIT_LOG_FOR`.
- **The Redis** of the [limits](RESILIENCE.md#many-instances), if there is one, has addresses and ids of users for a
  minute.
- **E-mails that wait** are encrypted, and go away when they are sent or after a few hours. What counts mistakes, such
  as the ones with a password, is forgotten within a day.
- **Backups** of the database are yours: a backup brings back who was forgotten. Keep them for a shorter time than what
  you promise, and erase again who is in the [events](#the-other-systems) after you restore one.

The database itself is asked by a test whether some table points to a user, or has an e-mail or an address, that is not
in this list. A new table does not pass until somebody says what becomes of it.

## The other systems

Janus knows only what is in Janus. The systems that got the user through [events](EVENTS.md) have their own copy, and
have to forget it when they hear `org.janus.user.erased`:

```json
{"type": "org.janus.user.erased", "subject": "9b2e3a52-0d2f-4a8e-9d52-3f0a1c7b6e21", "data": {"actor": {"type": "USER"}}}
```

The topics have a copy as well when the events carry who the user is (`EVENTS_PERSONAL_DATA`). Kafka deletes the old
messages by itself: choose a `retention.ms` for those topics that is no longer than what you promise.
