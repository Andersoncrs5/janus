# What Could Not Be Delivered

Janus delivers events to Kafka, e-mails to a mail server and logouts to applications. All of it waits in the database
and goes again by itself when something is out. What still cannot be delivered becomes a **dead letter**: nobody tries
it anymore, nothing waits behind it, and it stays in the table `dead_letters` until an operator decides.

| Queue            | When it gives up                                                                                                                                                                         | Type                | About                          |
|------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------|--------------------------------|
| `events`         | Kafka never takes the event or the [notification](NOTIFICATIONS.md) as it is, for example because it is too large. When Kafka or a topic is out, the events wait for as long as it takes | Type of the event   | Subject of the event           |
| `emails`         | The mail server refuses the e-mail (codes 550 to 554), or its time is over: a link does not work anymore, or a day went by                                                               | Subject line        | Not shown                      |
| `logout-notices` | The application did not take the logout in a day                                                                                                                                         | `logout`            | `client_id` of the application |
| `commands`       | Janus did not do what an application asked for in a [message](COMMANDS.md): not allowed, wrong data, or it [failed after every wait](COMMANDS.md#when-it-goes-wrong)                     | Type of the command | `id` of the message            |

## Who gets to know

- **The operators.** Everybody who may see the letters (`dead-letters:read`) is told in half a minute, by e-mail, or in
  whichever way [another system](NOTIFICATIONS.md) reaches them. The warning says how many letters there are and from
  which queues. What comes in the hour after it goes into the next one, so a thousand letters are one warning
  (`DEAD_LETTER_WARNINGS_EVERY`). Only confirmed addresses get e-mails.
- **The team on call.** Prometheus has the alert [`JanusDeadLetters`](../../ops/docs/RUNBOOKS.md#janusdeadletters) for
  as long as a letter waits, which also works when it is the e-mails that nobody can deliver.
- **The application** whose command was refused, in the topic of the [answers](COMMANDS.md).

`DEAD_LETTER_WARNINGS=false` turns the first one off.

## Look at them

```bash
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/v1/dead-letter?queue=events"
```

```json
{
  "content": [
    {
      "id": "0c4dbb9c-6b0f-4a0c-9d52-3f6c2f0c6a7e",
      "queue": "events",
      "type": "role-permission.created",
      "subject": "5b0c2a34-6f51-4d1c-8f0e-0d4a0f7b7d11",
      "reason": "The message is 1312712 bytes when serialized which is larger than 1048576",
      "createdAt": "2026-12-24T14:32:05.123456Z",
      "diedAt": "2026-12-24T14:32:06.2Z",
      "traceId": "0af7651916cd43dd8448eb211c80319c"
    }
  ]
}
```

- `queue`, `type`, `subject`, `reason`, `id`, `createdAt_min`, `createdAt_max`, `diedAt_min` and `diedAt_max`
  [filter the list](LISTS.md), which has the newest message first.
- `traceId` finds the request that it comes from in the traces, in the logs and in the audit log.
- `GET /v1/dead-letter/{id}` also has the `payload`. The one of an e-mail never shows up: it may have a link that resets
  a password, and is encrypted.

## Decide

| Endpoint                                   | Permission             | What it does                                                              |
|--------------------------------------------|------------------------|---------------------------------------------------------------------------|
| `POST /v1/dead-letter/{id}/resend`         | `dead-letters:resend`  | Puts the letter in its queue again. It keeps its id                       |
| `POST /v1/dead-letter/resend?queue=events` | `dead-letters:resend`  | Does it for the oldest 500 letters of a queue, and says how many could go |
| `DELETE /v1/dead-letter/{id}`              | `dead-letters:discard` | Throws the letter away for good                                           |

Fix the reason first, or the letter comes back. The answer is 409 when it would be of no use: the link in an e-mail does
not work anymore, the application does not want to hear about logouts, or the kind of event is turned off. The letter
stays where it is then.

An event that goes again comes after newer ones about the same subject. That is why consumers look at the `time` of
[each message](EVENTS.md#the-state).

The audit log says who sent what again (`dead-letter.resent`) and who threw it away (`dead-letter.discarded`). Letters
that nobody touches are deleted after 90 days ([`KEEP_DEAD_LETTERS_FOR`](RETENTION.md)).

## Hear about them

There should be none. The metric `janus_queue_size{queue="dead-letters"}` says how many there are, and
`janus_queue_age_seconds{queue="dead-letters"}` since when: alert when the first one is above zero. Each one also is an
error in the log, with its id and its reason.
