# Devices

Janus knows with what each user logs in: a browser, an application on a phone, a program on a computer. The users see
their devices, trust the ones that are theirs, and throw out the one that they lost.

A device is not a session. A session is one login and ends; the device stays, and has many of them.

## How Janus knows a device again

The first login with a device gets a `deviceToken`, once:

```http
POST /v1/auth/login
X-Device-Fingerprint: 6f1c1a0e-installation

{ "email": "ana@example.com", "password": "…" }
```

```json
{
  "data": {
    "status": "AUTHENTICATED",
    "token": "eyJ…",
    "refreshToken": "…",
    "deviceToken": "h3Jq…"
  }
}
```

The application keeps it where it keeps the refresh token, but does not delete it at a logout, and sends it from then
on:

| Header                 | When             | What it is                                                       |
|------------------------|------------------|------------------------------------------------------------------|
| `X-Device-Token`       | Once you have it | The `deviceToken` of the first login. Keep it like a password    |
| `X-Device-Fingerprint` | If you want      | Any text that stays the same on this device and is not on others |

Send them when the user registers, at every step of a login (`/v1/auth/login`, `/v1/auth/login/mfa`,
`/v1/passkey/login`), and when they change the password. The pages of Janus do the same by themselves, with a cookie
that no script can read.

Who does not send the token still gets in. Each login is a new device then, and the list of the user gets long: Janus
keeps the last 100 (`DEVICES_PER_USER`).

**The fingerprint is up to you.** Janus does not measure the browser, because the measures that tell people apart also
follow them around, and laws such as the LGPD want a reason for it. A good fingerprint is the id of the installation, or
the id that the phone gives to your application. Janus only keeps its hash. When it changes, the token still works, but
Janus does not trust the device anymore: somebody may have carried the token to another machine.

## Trust a device

Somebody with a second factor does not want to give a code each morning on the same laptop. There are two ways to trust
a device:

- while they log in, with `"trustDevice": true` in `POST /v1/auth/login/mfa`, or the checkbox in the page of Janus;
- later, with `POST /v1/device/{id}/trust`, after a login of the last ten minutes, with the second factor if they have
  one.

For the next 30 days (`DEVICE_TRUST_FOR`) the password is enough on that device. That is all that the trust does:

- The session says `pwd` and nothing else, because nobody gave a code. The roles in `MFA_REQUIRED_ROLES` still ask for
  one, and so do the [sensitive changes](SECURITY.md).
- It ends when the password changes, when the user adds a second factor or is deactivated, when the fingerprint changes,
  when the device becomes suspicious, and with `DELETE /v1/device/{id}/trust`.
- The user gets an e-mail when an account trusts another device.
- `DEVICE_TRUST_ENABLED=false` turns it off for everybody at once, also for the devices that are trusted already.

## When a device is suspicious

| What happens                                               | What Janus does                                                 |
|------------------------------------------------------------|-----------------------------------------------------------------|
| The token comes from a program that cannot be the same one | Both devices are suspicious, and the one that came is a new one |
| The token of a device that the user threw out comes back   | The one that came is a new, suspicious device                   |
| A refresh token of a session on the device comes back      | The session ends, as always, and its device is suspicious       |

"Cannot be the same one" means another browser or another system: a token of Chrome on Windows that comes from Firefox
on Linux. A new version of the same browser is the same device.

A suspicious device still gets in with what the account asks for, because who has the password and the second factor may
be the user, and Janus does not lock people out of their account for a guess. But it is not trusted, the user gets an
[urgent notice](NOTIFICATIONS.md), and `device.suspected` goes to the [events](EVENTS.md). To trust the device takes the
suspicion away.

## See and change them

| Request                                     | What it does                                                                          |
|---------------------------------------------|---------------------------------------------------------------------------------------|
| `GET /v1/device`                            | The devices of the user, with [filters and orders](LISTS.md)                          |
| `GET /v1/device/{id}`                       | One of them                                                                           |
| `PATCH /v1/device/{id}`                     | Gives it a name, such as "Work laptop"                                                |
| `POST /v1/device/{id}/trust`                | Trusts it                                                                             |
| `DELETE /v1/device/{id}/trust`              | Stops trusting it                                                                     |
| `POST /v1/device/{id}/revoke`               | Throws it out: its sessions end, its token is worth nothing, and it stays in the list |
| `DELETE /v1/device/{id}`                    | Forgets it: its sessions end, and nothing of it is left                               |
| `GET /v1/device/user`                       | The devices of everybody, or of one user, for who has `devices:read`                  |
| `POST /v1/device/user/{userId}/{id}/revoke` | Throws out the device of somebody, for who has `devices:revoke`                       |

`GET /v1/device?isSuspicious=true` shows what to look at first, and `?isRevoked=true` the history of what was thrown
out. `current` tells which device asks, when the request has the header `X-Device-Token`.

**Lost a phone?** Revoke it. To forget it also ends the sessions, but then Janus does not know the token anymore, and
cannot warn when it comes back.

A device that nobody used goes away with the other [access records](RETENTION.md), after 185 days.

## What was decided, and why

- **A token and not a fingerprint knows the device.** A fingerprint is a guess: two phones of the same model look alike,
  and an update makes a phone look like another one. A random token is right or wrong. The fingerprint only takes trust
  away and never gives it.
- **Janus only takes tokens that it gave.** One that a program invents is not in the database, and gets a new one in its
  place, so nobody can choose the token of somebody else before their first login.
- **Two users of one browser share the token** and have a device each. What one of them does with theirs, such as to
  trust it, says nothing about the other.
- **The use of a device never waits.** Two sessions of a device that go on at the same time do not wait for each other
  to write when it was seen: one of them writes it.
