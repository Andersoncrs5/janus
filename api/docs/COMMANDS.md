# Commands from Other Systems

Applications can ask Janus to do something with a message in Kafka instead of a call to the API. That is useful when
nobody waits for the answer: a shop that creates its customers, a system for employees that turns their accounts off.
The message waits in Kafka while Janus is out, Janus does it once however often it comes, and tells the application how
it went in another topic.

```text
application ── janus.commands ──▶ inbox ──▶ the same rules as the API ──▶ janus.command-result ──▶ application
                 ▲                  │
                 │                  ├── something is wrong with Janus ──▶ janus.commands.retry_… ──┐
                 └──────────────────┼────────────────────── after a while ─────────────────────────┘
                                    └── what cannot be done ──▶ dead letters ──▶ an operator decides
```

## Turn them on

```bash
COMMANDS_ENABLED=true
KAFKA_BOOTSTRAP_SERVERS=kafka:9092
```

Create the topics before, all of them with the same number of partitions. A command stays in the partition with the same
number wherever it goes, which keeps the order.

| Topic                                                                                        | What for                                                      | Who may write | Who may read        |
|----------------------------------------------------------------------------------------------|---------------------------------------------------------------|---------------|---------------------|
| `janus.commands`                                                                             | What applications ask for                                     | Applications  | Janus               |
| `janus.commands.retry_10000`, `janus.commands.retry_60000` and `janus.commands.retry_600000` | Commands that [wait for another attempt](#when-it-goes-wrong) | Only Janus    | Only Janus          |
| `janus.commands.dlt`                                                                         | Commands that nobody could do                                 | Only Janus    | Who looks into them |

All instances of Janus share the work, in the consumer groups `janus` and `janus-retries`, and the commands with the
same key are done in order. [CONFIGURATION.md](CONFIGURATION.md#events) has the settings that change the names.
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
- Janus looks at the token when it takes the message for the first time. A token lasts 15 minutes, so a command that
  waited for longer until then is refused with `invalid_token`: send it again, with a new `id` and a new token.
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

[asyncapi.yaml](../src/main/resources/META-INF/asyncapi.yaml) says for programs which fields each command has.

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

## When it goes wrong

It makes a difference what is wrong:

| What                                                            | What Janus does                                                                                                                     |
|-----------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------|
| The command: not allowed, wrong data, not possible              | Answers at once. Another attempt would end in the same way                                                                          |
| The message: nobody can read it                                 | It goes to `janus.commands.dlt` and to the operators at once                                                                        |
| Janus, with this command                                        | The command waits for 10 seconds, then for a minute, then for 10 minutes. The commands with other keys go on. After that it is dead |
| Janus, with everything: the database is out                     | Janus takes no other command, and tries the same one until it works. None is lost                                                   |
| An instance stops, or Kafka gives its partitions to another one | The command that it could not finish comes again there                                                                              |

- **The order stays.** While a command waits, the later ones with the same key wait behind it, in the same topic. So
  nobody turns an account on again with an old command that had to wait. Commands without a key do not wait for others.
- **Nothing happens twice.** The [inbox](#operators) remembers every command, also the ones that wait, whatever Kafka
  delivers again.
- **The token may be over meanwhile.** Janus knows which command waits, from whom, and that nobody changed it since. The
  application must still be active, and may do what it may do at that moment.
- **A dead command** is in two places: in `janus.commands.dlt` for tools that look at Kafka, without the token, and as a
  [dead letter](DEAD_LETTERS.md) for the operators, who can do it later. The headers `delayed-retry-…` say why, and
  where it came from.

`COMMANDS_RETRY_TOPICS` chooses other waits: as many topics as you like, with the milliseconds at the end of each name.

## Operators

- `GET /v1/inbox` lists the commands that came, from whom, and what became of them. It needs `inbox:read`.
- What was refused also is a [dead letter](DEAD_LETTERS.md) in the queue `commands`. Sending it again does the command
  **in the name of the operator**, who needs the permission for it. That is a way to approve what an application may not
  do by itself. The application hears that it is completed after all.
- `GET /v1/inbox?status=WAITING` lists the ones that wait, with how often and until when.
- The audit log says which application did what, with the trace of the message.
- `janus_deliveries_total{queue="commands"}` counts them: `delivered` is done, `postponed` waits,
  `refused` and `given-up` are not done. `janus_queue_size{queue="commands"}` says how many wait now.

Whoever can write to the topic can send anything, but without a good token nothing happens. Let only your applications
write to it anyway, and only Janus to the others.

## When instances come and go

An instance that stops finishes the command that it is doing, gives its partitions back and leaves the group, so the
others go on at once. The partitions move with the *cooperative sticky* protocol of Kafka: only those that have to move
stop for a moment. When an instance dies without a word Kafka notices it after 45 seconds, and gives its partitions to
the others. Until then their commands wait.
