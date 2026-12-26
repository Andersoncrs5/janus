# Notifications

Janus knows what the users have to hear: that somebody asked for another password, that the login in two steps is off,
that an API key stops working soon. How they hear it is the work of another system, which knows the providers of e-mail,
SMS and push, the language of each user and what they prefer.

Janus hands each notification over in Kafka topics whose names end in `notify`. Without such a system, Janus sends the
e-mails by itself, through [your mail server](CONFIGURATION.md#e-mails), and there is no SMS and no push.

## Turn them on

| Variable                  | Default          | What it is                                                               |
|---------------------------|------------------|--------------------------------------------------------------------------|
| `NOTIFY_ENABLED`          | `false`          | Whether another system reaches the users. Janus sends the e-mails if not |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | The brokers, separated by commas                                         |

There is a topic for each way to reach somebody, because another provider takes care of it. A consumer that only sends
SMS never sees an e-mail address.

| Topic                     | What it is for                                             | Variables                                              |
|---------------------------|------------------------------------------------------------|--------------------------------------------------------|
| `janus.email.notify`      | E-mails with news                                          | `NOTIFY_EMAIL_ENABLED`, `NOTIFY_EMAIL_TOPIC`           |
| `janus.email-link.notify` | E-mails whose link lets in whoever has it                  | `NOTIFY_EMAIL_LINK_ENABLED`, `NOTIFY_EMAIL_LINK_TOPIC` |
| `janus.sms.notify`        | Text messages, only for what is urgent                     | `NOTIFY_SMS_ENABLED`, `NOTIFY_SMS_TOPIC`               |
| `janus.push.notify`       | Push notifications for the devices of the user             | `NOTIFY_PUSH_ENABLED`, `NOTIFY_PUSH_TOPIC`             |
| `janus.in-app.notify`     | What the applications show inside of them, as under a bell | `NOTIFY_IN_APP_ENABLED`, `NOTIFY_IN_APP_TOPIC`         |

`..._ENABLED=false` turns off a channel alone. Janus goes on sending the e-mails of a channel that is off, so
`NOTIFY_EMAIL_LINK_ENABLED=false` keeps the links out of Kafka.

Create the topics before:

```shell
kafka-topics.sh --bootstrap-server localhost:9092 --create --topic janus.email.notify --partitions 3 \
  --config retention.ms=86400000
kafka-topics.sh --bootstrap-server localhost:9092 --create --topic janus.email-link.notify --partitions 3 \
  --config retention.ms=3600000
```

Who reads `janus.email-link.notify` can choose the password of anybody who asked for a new one. Give the right to read
it (an ACL) only to the system that sends the e-mails, use a connection with TLS (`KAFKA_SECURITY_PROTOCOL=SASL_SSL`),
and let Kafka forget the messages after an hour, as above.

## What a message looks like

A [CloudEvent](https://cloudevents.io) 1.0, like the [events](EVENTS.md#what-a-message-looks-like), with the id of the
user as the key: the messages about somebody arrive in order.
[asyncapi.yaml](../src/main/resources/META-INF/asyncapi.yaml) describes them for programs.

```json
{
  "specversion": "1.0",
  "id": "0c4dbb9c-6b0f-4a0c-9d52-3f6c2f0c6a7e",
  "source": "https://id.example.com",
  "type": "org.janus.notification.email",
  "subject": "5b0c2a34-6f51-4d1c-8f0e-0d4a0f7b7d11",
  "time": "2026-12-24T14:32:05.123456Z",
  "datacontenttype": "application/json",
  "data": {
    "template": "password-changed",
    "recipient": {
      "userId": "5b0c2a34-6f51-4d1c-8f0e-0d4a0f7b7d11",
      "email": "ana@example.com"
    },
    "urgent": true,
    "expiresAt": "2026-12-25T14:32:05.123456Z",
    "content": {
      "subject": "Your password changed",
      "text": [
        "Your account has another password. Every device has to log in again.",
        "It happened on 24 December 2026 at 14:32 UTC."
      ],
      "advice": [
        "If it was not you, reset your password now, and tell the people who run this service."
      ]
    },
    "facts": {
      "occurredAt": "2026-12-24T14:32:05.123456Z"
    }
  }
}
```

- `template` says what it is about, for a system that has its own texts, in the language of the user.
- `content` is a text that is ready to send. Its `action` is there when the user can do something: `{"label": "Choose
  another password", "link": "https://…"}`.
- `facts` has what the text says, for programs. Every template has its own.
- `recipient.email` is only in the messages for e-mails. The other channels get the `userId`, and find the phone or the
  device by themselves.
- `expiresAt` is when it stops being of use, for example because the link does not work anymore.

## What the other system has to do

1. **Send each `id` once.** A message may come twice, when an instance stops at a bad moment.
2. **Throw away what comes after `expiresAt`.** Nobody wants yesterday's code.
3. **Write only to the address in the message.** Janus only gives the address when the user proved that it is theirs, or
   when the message asks for that proof. Otherwise anybody could fill the mailbox of somebody else.
4. **Keep names out of the texts** of `confirm-email` and `invitation`. Whoever creates an account chooses the name, and
   would send any text to a stranger with it.
5. **Never write `action.link` to a log.**

## The templates

Urgent means that somebody else may be in the account, or has a new way into it. Only those go by SMS.

| Template                 | Urgent | When                                                                                     | Facts                                            |
|--------------------------|--------|------------------------------------------------------------------------------------------|--------------------------------------------------|
| `confirm-email`          | no     | A new account has this address. Has a link                                               |                                                  |
| `confirm-new-email`      | no     | Somebody wants to use this address in their account. Has a link                          |                                                  |
| `reset-password`         | no     | Somebody asked for another password. Has a link                                          |                                                  |
| `invitation`             | no     | An operator created an account for the user. Has a link                                  |                                                  |
| `email-changed`          | yes    | The account has another address. It goes to the one before                               |                                                  |
| `new-login`              | no     | A login from another place, or with another program                                      | `ipAddress`, `occurredAt`, `oddities`, `program` |
| `suspicious-login`       | yes    | A login from another place with another program, or after many wrong passwords           | `ipAddress`, `occurredAt`, `oddities`, `program` |
| `password-changed`       | yes    | The account has another password                                                         | `occurredAt`                                     |
| `second-factor-enabled`  | no     | The login asks for a code after the password                                             | `occurredAt`                                     |
| `second-factor-disabled` | yes    | The login does not ask for it anymore                                                    | `occurredAt`                                     |
| `recovery-codes-renewed` | no     | The user has new recovery codes                                                          | `occurredAt`                                     |
| `recovery-code-used`     | yes    | Somebody logged in with a recovery code                                                  | `occurredAt`                                     |
| `passkey-added`          | yes    | The account has a new passkey                                                            | `occurredAt`                                     |
| `passkey-removed`        | no     | The account has a passkey less                                                           | `occurredAt`                                     |
| `social-login-added`     | yes    | An account at another system lets somebody in here                                       | `occurredAt`                                     |
| `social-login-removed`   | no     | It does not anymore                                                                      | `occurredAt`                                     |
| `device-trusted`         | no     | A device needs no code after the password for a while                                    | `occurredAt`                                     |
| `api-key-created`        | no     | The user has a new API key                                                               | `occurredAt`                                     |
| `api-key-expiring`       | no     | An API key stops working soon                                                            | `keyId`, `start`, `worksUntil`                   |
| `data-copied`            | yes    | Somebody got a copy of the data of the account                                           | `occurredAt`                                     |
| `impersonated`           | yes    | An operator acts as the user for a short time. Not with `IMPERSONATION_TELLS_USER=false` | `occurredAt`, `reason`                           |
| `dead-letters`           | no     | For operators: something [could not be delivered](DEAD_LETTERS.md#who-gets-to-know)      | `howMany`, `queues`                              |
| `session-copied`         | yes    | The same login was used in two places, so Janus ended it in both                         | `occurredAt`                                     |

## How it works inside

Whoever has something to tell calls `INotifyUseCase`, in the transaction of the change. The use case chooses the
channels and writes a message for each one in the outbox, encrypted, with the keys of `JANUS_ENCRYPTION_KEY`. The job
that publishes the [events](EVENTS.md) takes it to its topic. So:

- nobody hears about a change that did not happen, and nothing is lost while Kafka is out,
- who reads the database does not see the links,
- a message that Kafka never takes becomes a [dead letter](DEAD_LETTERS.md) of the queue `events`,
- the trace of the request goes on in the system that sends the notification.
