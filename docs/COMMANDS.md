# Commands from Other Systems

Applications can ask Janus to do something with a message in Kafka instead of a call to the API. That is useful when
nobody waits for the answer: a shop that creates its customers, a system for employees that turns their accounts off.
The message waits in Kafka while Janus is out, Janus does it once however often it comes, and tells the application how
it went in another topic.

```text
application ── janus.commands ──▶ inbox ──▶ the same rules as the API ──▶ janus.command-result ──▶ application
                                    │
                                    └── what cannot be done ──▶ dead letters ──▶ an operator decides
```

## Turn them on

```bash
COMMANDS_ENABLED=true
KAFKA_BOOTSTRAP_SERVERS=kafka:9092
```

Create the topic `janus.commands` before, with the partitions that you need. All instances of Janus share the work, and
the commands with the same key are done in order. `COMMANDS_TOPIC` and `COMMANDS_GROUP` change the names, and
`EVENTS_ENABLED=true` is what makes the answers go out. In development mode all of it is on.

## Send one

1. Register the application with the permissions that it needs, and get a token for itself, as in
   [OAUTH.md](OAUTH.md). The token must be for the API of Janus.
2. Send a [CloudEvent](https://cloudevents.io) 1.0 in structured mode, the same structure that the
   [events](EVENTS.md) of Janus have, with the token in the header `authorization`.

| Header          | Value                                                                                                       |
|-----------------|-------------------------------------------------------------------------------------------------------------|
| `authorization` | `Bearer <access token>`                                                                                     |
| `traceparent`   | The trace of the request, as in the W3C trace context. Optional: Janus goes on with it, up to the audit log |

```json
{
  "specversion": "1.0",
  "id": "5f0f9b0e-7d0c-4b7e-9d7e-0a8f5f3c9a11",
  "source": "https://shop.example.com",
  "type": "org.janus.user.create",
  "datacontenttype": "application/json",
  "data": {
    "email": "ana@example.com",
    "fullName": "Ana Souza"
  }
}
```

- `id` is yours, up to 200 characters. Janus does a command of your application with the same `id` only once in 30 days
  ([`KEEP_INBOX_FOR`](RETENTION.md)), so send the same message again whenever you are not sure.
- The key of the message is what has to stay in order, such as the e-mail or the id of the user.
- Janus looks at the token when it takes the message. A token lasts 15 minutes, so a command that waited for longer is
  refused with `invalid_token`: send it again, with a new `id` and a new token.
- Never send passwords. Kafka keeps the messages. New users choose a password with the link in an e-mail.

## What you can ask for

The rules are the ones of the API: an application needs the same permission, and nobody gives away more than they have.

| Type (`org.janus.…`)     | Permission                | `data`                                                                  | `resultId` |
|--------------------------|---------------------------|-------------------------------------------------------------------------|------------|
| `user.create`            | `users:create`            | `email`, and `username` and `fullName` if you know them                 | user       |
| `user.activate`          | `users:update`            | `userId`                                                                | user       |
| `user.deactivate`        | `users:update`            | `userId`                                                                | user       |
| `user.delete`            | `users:delete`            | `userId`                                                                | user       |
| `role.create`            | `roles:create`            | `name`, `slug`, `description`                                           | role       |
| `permission.create`      | `permissions:create`      | As in `POST /v1/permission`                                             | permission |
| `user-role.create`       | `user-roles:assign`       | `userId`, `role` (slug), `expiresAt`                                    | user       |
| `user-role.delete`       | `user-roles:revoke`       | `userId`, `role` (slug)                                                 | user       |
| `role-permission.create` | `role-permissions:assign` | `role` (slug), `permission` (slug), `effect`, `conditions`, `expiresAt` | role       |
| `role-permission.delete` | `role-permissions:revoke` | `role` (slug), `permission` (slug)                                      | role       |

[asyncapi.yaml](asyncapi.yaml) says for programs which fields each command has.

## Hear how it went

Every command ends with one message in the topic `janus.command-result`, whose `subject` and key are the `id` of the
command:

| Type                                 | `data`                                                                        |
|--------------------------------------|-------------------------------------------------------------------------------|
| `org.janus.command-result.completed` | `commandId`, `source`, `command` and `resultId`: what the command was done to |
| `org.janus.command-result.refused`   | `commandId`, `source`, `command`, `code` for programs and `reason` for people |

| `code`                        | What to do                                                                               |
|-------------------------------|------------------------------------------------------------------------------------------|
| `invalid_token`               | The token is missing, over, or not for Janus. Send the command again with a new one      |
| `forbidden`                   | The application needs another permission, or may do less than what it gives away         |
| `unknown_command`             | There is no such type                                                                    |
| `invalid_data`, `bad_request` | Something in `data` is missing or wrong. `reason` says what                              |
| `not_found`, `conflict`       | The same as in the API: what it is about does not exist, or exists already               |
| `internal_server_error`       | Something is wrong in Janus. The log says what, and an operator can do the command later |

A message that is no CloudEvent has no `id` to answer to, so nobody hears about it except the operators.

## Operators

- `GET /v1/inbox` lists the commands that came, from whom, and what became of them. It needs `inbox:read`.
- What was refused also is a [dead letter](DEAD_LETTERS.md) in the queue `commands`. Sending it again does the command **in
  the name of the operator**, who needs the permission for it. That is a way to approve what an application may not do by
  itself. The application hears that it is completed after all.
- When the database is out Janus does not take the next command. It tries the same one again until it works, so none
  is lost. A command that fails five times while the database works becomes a dead letter, and the others go on.
- The audit log says which application did what, with the trace of the message.
- `janus_deliveries_total{queue="commands"}` counts them: `delivered` is done, `refused` and `given-up` are not.

Whoever can write to the topic can send anything, but without a good token nothing happens. Let only your applications
write to it anyway.
