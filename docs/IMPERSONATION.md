# Operators Who Act as a User

"It does not work for me" is hard to answer without seeing what the user sees. An operator with the permission
`users:impersonate` may act as a user for fifteen minutes, without a password of the user and without pretending to be
them: all the time, Janus knows who really is there, and says so.

Only the role `MASTER` has the permission at first. Give it to few people, in a role of its own.

## Do it

```bash
curl -X POST "$JANUS/v1/user/$USER_ID/impersonation" \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"reason": "Ticket 4512"}'
```

```json
{
  "data": {
    "token": "eyJhbGciOiJSUzI1NiJ9…",
    "expToken": "2030-01-01T10:15:00Z",
    "sessionId": "5b7f0c43-6d2e-4c0a-8d0b-2f5b1f0d3a77",
    "user": {"id": "4f1c…", "username": "ana"}
  },
  "message": "You act as this user now!"
}
```

The request needs a login of the last ten minutes. The token is a token of the user in every endpoint of Janus. There is
no refresh token: who needs longer asks again. `POST /v1/auth/logout` with that token ends it before its time.

## What it does not do

- It does not work for a user who may do more than the operator, for the operator themselves, or for an account that is
  not active.
- It does not open what is about how the user gets in, or who else may: passwords, second factors, passkeys, logins at
  other systems, API keys, allowed applications, other sessions, the copy of the data and the end of the account. Those
  answer 403.
- It does not log the operator in to other applications. Those send people to the login page of Janus, where the token
  is of no use.
- It does not last longer than the permission. When the operator loses it, logs out everywhere or is deleted, the token
  stops at once.

## Who knows

| Who                             | How                                                                                                                                                           |
|---------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------|
| The user                        | Gets a [message](NOTIFICATIONS.md#the-templates) at once, with the reason, and sees it in `GET /v1/session/me`, where they can end it                         |
| The auditor                     | The [audit log](AUDIT.md) has `session.impersonated`, and then each change with `actorType: OPERATOR`, the operator in `actorId` and the user in `actingAs`   |
| Whoever reads the log           | Every line says `OPERATOR:9b2e… as USER:4f1c…`, the [log of the requests](AUDIT.md#every-request) has `actingAs`, and the traces have `janus.actor.acting_as` |
| Other systems                   | The [events](EVENTS.md) have the operator in `actor`, and the user in `actor.actingAs`                                                                        |
| An application behind a gateway | The header [`X-Janus-Operator`](ACCESS.md)                                                                                                                    |
| Who reads the token             | The claim `act`, as in RFC 8693: `{"sub": "4f1c…", "act": {"sub": "9b2e…"}}`                                                                                  |

The user does not learn who the operator is, only that it was one.

An application that uses the tokens of Janus should look at `act` before it does something that cannot be undone, such
as a payment.

## Settings

| Variable                   | Default | What it does                                                                                      |
|----------------------------|---------|---------------------------------------------------------------------------------------------------|
| `IMPERSONATION_ENABLED`    | `true`  | `false` turns it off for everybody                                                                |
| `IMPERSONATION_LIFETIME`   | `PT15M` | How long at a time                                                                                |
| `IMPERSONATION_TELLS_USER` | `true`  | `false` when an investigation needs that the user does not know. The audit log has it in any case |
