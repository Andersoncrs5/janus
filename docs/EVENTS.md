# Events for Other Systems

Janus tells other systems what happens to users, roles, permissions, sessions, devices and signing keys through Kafka
topics. An application can use them to welcome a new user, to delete the data of one who is gone, or to forget what it
knows about the permissions of somebody.

Who has to reach the users, by e-mail, SMS or push, finds what to tell them in topics of its own:
[Notifications](NOTIFICATIONS.md).

## Turn them on

| Variable                  | Default          | What it is                                   |
|---------------------------|------------------|----------------------------------------------|
| `EVENTS_ENABLED`          | `false`          | Whether the events are written and published |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | The brokers, separated by commas             |

Each kind of event has a topic of its own, so an application only listens to what it needs. Create the topics before,
with as many partitions as you want. Each kind has two variables, with its name in capital letters:

| Topic                   | What it tells about                                               | Variables                                                        |
|-------------------------|-------------------------------------------------------------------|------------------------------------------------------------------|
| `janus.user`            | Users                                                             | `EVENTS_USER_ENABLED`, `EVENTS_USER_TOPIC`                       |
| `janus.user-role`       | Who has which role                                                | `EVENTS_USER_ROLE_ENABLED`, `EVENTS_USER_ROLE_TOPIC`             |
| `janus.role`            | Roles                                                             | `EVENTS_ROLE_ENABLED`, `EVENTS_ROLE_TOPIC`                       |
| `janus.role-permission` | What each role may do                                             | `EVENTS_ROLE_PERMISSION_ENABLED`, `EVENTS_ROLE_PERMISSION_TOPIC` |
| `janus.group`           | Groups, and which roles each one gives                            | `EVENTS_GROUP_ENABLED`, `EVENTS_GROUP_TOPIC`                     |
| `janus.group-member`    | Who is in which group                                             | `EVENTS_GROUP_MEMBER_ENABLED`, `EVENTS_GROUP_MEMBER_TOPIC`       |
| `janus.permission`      | Permissions                                                       | `EVENTS_PERMISSION_ENABLED`, `EVENTS_PERMISSION_TOPIC`           |
| `janus.session`         | Logins and their end                                              | `EVENTS_SESSION_ENABLED`, `EVENTS_SESSION_TOPIC`                 |
| `janus.device`          | With what users log in                                            | `EVENTS_DEVICE_ENABLED`, `EVENTS_DEVICE_TOPIC`                   |
| `janus.api-key`         | API keys                                                          | `EVENTS_API_KEY_ENABLED`, `EVENTS_API_KEY_TOPIC`                 |
| `janus.oauth-client`    | Applications                                                      | `EVENTS_OAUTH_CLIENT_ENABLED`, `EVENTS_OAUTH_CLIENT_TOPIC`       |
| `janus.command-result`  | What became of the [commands](COMMANDS.md) that applications sent | `EVENTS_COMMAND_RESULT_ENABLED`, `EVENTS_COMMAND_RESULT_TOPIC`   |
| `janus.signing-key`     | The keys that sign the tokens                                     | `EVENTS_SIGNING_KEY_ENABLED`, `EVENTS_SIGNING_KEY_TOPIC`         |

`..._ENABLED` is `true` when `EVENTS_ENABLED` is, and `false` turns off that kind alone. With the same name in several
`..._TOPIC` everything goes to one topic, in the order in which it happened.

The other settings of a Kafka client work the same way: `KAFKA_SECURITY_PROTOCOL`, `KAFKA_SASL_MECHANISM`,
`KAFKA_SASL_JAAS_CONFIG` and so on. While the events are off, nothing is written: turning them on does not tell about
the past.

## What a message looks like

[asyncapi.yaml](../src/main/resources/META-INF/asyncapi.yaml) describes all topics and messages for programs, in
[AsyncAPI](https://www.asyncapi.com)
3. Many tools show it as a page or generate code from it. A Janus that runs gives its own version away at
`/asyncapi.yaml`, without a token, so a consumer can check what it gets with the JSON Schema of each message. Every
event that the tests of Janus cause is checked with it too.

Each message is a [CloudEvent](https://cloudevents.io) 1.0 in structured mode, with the header
`content-type: application/cloudevents+json`. All of them have the same structure:

```json
{
  "specversion": "1.0",
  "id": "0c4dbb9c-6b0f-4a0c-9d52-3f6c2f0c6a7e",
  "source": "https://id.example.com",
  "type": "org.janus.user.created",
  "subject": "5b0c2a34-6f51-4d1c-8f0e-0d4a0f7b7d11",
  "time": "2026-12-24T14:32:05.123456Z",
  "datacontenttype": "application/json",
  "data": {
    "userId": "5b0c2a34-6f51-4d1c-8f0e-0d4a0f7b7d11",
    "actor": {
      "type": "USER",
      "id": "8c1f7c1e-2d7a-4a55-8d53-0b6f3f3f5c10"
    },
    "state": {
      "id": "5b0c2a34-6f51-4d1c-8f0e-0d4a0f7b7d11",
      "version": 0,
      "createdAt": "2026-12-24T14:32:05.12Z",
      "updatedAt": "2026-12-24T14:32:05.12Z",
      "deletedAt": null,
      "email": "ana@example.com",
      "username": "ana",
      "fullName": "Ana Souza",
      "isActive": true,
      "isEmailVerified": false,
      "lastLoginAt": null
    }
  }
}
```

- `id` is the same if the event comes twice.
- `source` is the address of the installation (`JANUS_ISSUER`).
- `subject` is who or what the event is about, and the key of the message.
- `data` has the ids, `actor` and `state`. No password and no secret ever goes to a topic.
- `changes` is in the events of updates and says what is not as it was: `[{"field": "name", "from": "Support", "to":
  "Help desk"}]`. For a user there are only the names of the `fields`, because what is in them is personal data.
- `actor` is who did it: `USER`, `API_KEY`, `APPLICATION`, `DELEGATED` (an application for a user), `ANONYMOUS` (nobody
  had logged in, as in a registration) or `SYSTEM` (Janus itself). The last two have no `id`.
- The headers have the W3C trace context, so the trace of the request that caused the event goes on in the consumer.

### The state

`state` says how things are after the event. An application that keeps a copy replaces what it has with it, and needs to
ask nothing else:

| Topic                   | What `state` is                                                                                                                           |
|-------------------------|-------------------------------------------------------------------------------------------------------------------------------------------|
| `janus.user`            | The user, as in `GET /v1/user/{userId}`. `EVENTS_PERSONAL_DATA=false` leaves the name and the e-mail out                                  |
| `janus.role`            | The role, as in `GET /v1/role/{id}`                                                                                                       |
| `janus.permission`      | The permission, as in `GET /v1/permission/{id}`                                                                                           |
| `janus.group`           | The group, as in `GET /v1/group/{id}`, and all its `roles`: `id`, `slug`                                                                  |
| `janus.group-member`    | `userId` and all the `groups` of the user: `id`, `name`                                                                                   |
| `janus.user-role`       | `userId` and the `roles` that somebody gave to the user: `id`, `slug`, `expiresAt`. Those of the [groups](ACCESS.md#groups) are not there |
| `janus.role-permission` | `roleId` and all the `permissions` of the role: `id`, `slug`, `effect` (`ALLOW` or `DENY`, which wins), `conditions`, `expiresAt`         |
| `janus.oauth-client`    | The application, as in `GET /v1/oauth-client/{id}`                                                                                        |

Two messages about the same `subject` may come in the wrong order when an operator sends one of them again. Keep the
`time` of the last one, and do not take the `state` of an older one.

`state` is `null` when the record is gone. The events of the other topics have no `state`. A role or a permission that
is turned off stays in the lists, so look at `isActive` in its own topic, and at `expiresAt`.

### Start to listen later

A new application did not hear what happened before it. There are two ways to know how everything is:

- An operator starts the [job](JOBS.md) `send-snapshot`, with `POST /v1/job/send-snapshot/run` and the permission
  `jobs:run`. For every record of the topics above there is an event such as `org.janus.user.snapshot`, with the same
  `state`. Nothing happened to the record, so who listens already only gets what it has. New events may wait a bit
  meanwhile.
- The topics above keep the last event of each subject for ever, with `cleanup.policy=compact`, and the new application
  reads them from the start. That needs no operator, and Kafka keeps the names and the e-mails of the users until
  they are deleted.

Keep the `time` of each `state`, as said before. A snapshot is a minute older than it could be, so that it never wins
against a change that happens while Janus writes it.

## The events

The `data` of all of them has the id of the subject. The third column has what else is there.

| Type                                      | Subject     | Data                                               | What happened                                                                                                                                                |
|-------------------------------------------|-------------|----------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `org.janus.user.created`                  | user        |                                                    | There is a new user, who registered or was created                                                                                                           |
| `org.janus.user.updated`                  | user        | `fields`                                           | The username or the name changed                                                                                                                             |
| `org.janus.user.activated`                | user        |                                                    | The user may log in again                                                                                                                                    |
| `org.janus.user.deactivated`              | user        |                                                    | The user cannot log in anymore, and all the sessions ended                                                                                                   |
| `org.janus.user.erased`                   | user        |                                                    | Janus does not know who the user was anymore. [Forget them too](PERSONAL_DATA.md#the-other-systems)                                                          |
| `org.janus.user.data-copied`              | user        |                                                    | Somebody got a copy of everything that Janus knows about the user                                                                                            |
| `org.janus.user.deleted`                  | user        |                                                    | The user is gone                                                                                                                                             |
| `org.janus.user.password-changed`         | user        |                                                    | The user has another password, and all the sessions ended                                                                                                    |
| `org.janus.user.claimed`                  | user        |                                                    | Somebody proved for the first time that the e-mail is theirs, with a link to choose the password. Whatever was in the account before may be of somebody else |
| `org.janus.user.email-verified`           | user        |                                                    | The user proved that the e-mail is theirs                                                                                                                    |
| `org.janus.user.email-changed`            | user        |                                                    | The user has another e-mail, which is verified                                                                                                               |
| `org.janus.user.mfa-enabled`              | user        |                                                    | The user needs a second factor to log in                                                                                                                     |
| `org.janus.user.mfa-disabled`             | user        |                                                    | The user does not need a second factor anymore                                                                                                               |
| `org.janus.user.recovery-codes-renewed`   | user        |                                                    | The recovery codes from before do not work anymore                                                                                                           |
| `org.janus.user.recovery-code-used`       | user        |                                                    | Somebody used a recovery code in place of the authenticator app                                                                                              |
| `org.janus.user.passkey-added`            | user        | `passkeyId`                                        | The user has a new passkey                                                                                                                                   |
| `org.janus.user.passkey-removed`          | user        | `passkeyId`                                        | A passkey does not work anymore                                                                                                                              |
| `org.janus.user.social-login-added`       | user        | `socialLoginId`, `provider`                        | The user can log in with an account at another system, such as Google                                                                                        |
| `org.janus.user.social-login-removed`     | user        | `socialLoginId`, `provider`                        | The user cannot log in with that account anymore                                                                                                             |
| `org.janus.user.application-allowed`      | user        | `clientId`, `scopes`                               | The user let an application have what it asked for                                                                                                           |
| `org.janus.user.application-opened`       | user        | `clientId`, `sessionId`, `scopes`                  | The user logged in to an application                                                                                                                         |
| `org.janus.user.application-closed`       | user        | `clientId`                                         | The application gave up what it got from the user, as many do when the user logs out of them                                                                 |
| `org.janus.user.application-removed`      | user        | `clientId`                                         | The user, or an operator, took away what the application could have, and it has to ask again                                                                 |
| `org.janus.user.application-token-reused` | user        | `clientId`, `grantId`                              | Somebody showed a code or a refresh token of the application twice, so the tokens of that login ended. Somebody may have stolen it                           |
| `org.janus.api-key.created`               | user        | `keyId`                                            | A program can act for the user with a new API key                                                                                                            |
| `org.janus.api-key.revoked`               | user        | `keyId`                                            | An API key of the user does not work anymore                                                                                                                 |
| `org.janus.api-key.expiring`              | user        | `keyId`, `start`, `expiresAt`                      | An API key of the user stops working soon                                                                                                                    |
| `org.janus.session.started`               | user        | `sessionId`                                        | The user logged in                                                                                                                                           |
| `org.janus.session.unusual`               | user        | `sessionId`, `oddities`                            | The user logged in, but not as always: `NEW_PLACE`, `NEW_PROGRAM`, `MANY_FAILURES`, `COPIED_DEVICE`, `REVOKED_DEVICE`                                        |
| `org.janus.session.impersonated`          | user        | `sessionId`, `reason`                              | An operator [acts as the user](IMPERSONATION.md) for a short time. The user did not log in                                                                   |
| `org.janus.session.ended`                 | user        | `sessionId`                                        | Somebody or something ended a session. Nothing tells about one that expires                                                                                  |
| `org.janus.session.refresh-token-reused`  | user        | `sessionId`                                        | The session seems to be copied, so it ended                                                                                                                  |
| `org.janus.device.registered`             | user        | `deviceId`, `platform`                             | The user logged in with a [device](DEVICES.md) for the first time                                                                                            |
| `org.janus.device.trusted`                | user        | `deviceId`, `until`                                | A login with the device needs no second factor for a while                                                                                                   |
| `org.janus.device.trust-ended`            | user        | `deviceId`                                         | A login with the device needs the second factor again                                                                                                        |
| `org.janus.device.suspected`              | user        | `deviceId`, `reason`                               | Somebody else may have the device or its token: `COPIED_TOKEN`, `REVOKED_TOKEN`, `COPIED_SESSION`                                                            |
| `org.janus.device.revoked`                | user        | `deviceId`                                         | The device was thrown out, and its sessions ended                                                                                                            |
| `org.janus.device.forgotten`              | user        | `deviceId`                                         | The device is gone, and its sessions ended                                                                                                                   |
| `org.janus.role.created`                  | role        | `change`                                           | There is a new role                                                                                                                                          |
| `org.janus.role.updated`                  | role        | `change`, `changes`                                | The role changed, which includes to turn it on or off                                                                                                        |
| `org.janus.role.deleted`                  | role        | `change`                                           | The role is gone, and nobody has it anymore                                                                                                                  |
| `org.janus.permission.created`            | permission  | `change`                                           | There is a new permission                                                                                                                                    |
| `org.janus.permission.updated`            | permission  | `change`, `changes`                                | The permission changed, which includes to turn it on or off                                                                                                  |
| `org.janus.permission.deleted`            | permission  | `change`                                           | The permission is gone, and nobody has it anymore                                                                                                            |
| `org.janus.role-permission.created`       | role        | `permissionId`, `change`                           | The role has a permission more                                                                                                                               |
| `org.janus.role-permission.updated`       | role        | `permissionId`, `change`, `changes`                | The role has the permission in another way, for example until another date                                                                                   |
| `org.janus.role-permission.deleted`       | role        | `permissionId`, `change`                           | The role has a permission less                                                                                                                               |
| `org.janus.user-role.created`             | user        | `roleId`, `change`                                 | The user has a role more                                                                                                                                     |
| `org.janus.user-role.deleted`             | user        | `roleId`, `change`                                 | The user has a role less                                                                                                                                     |
| `org.janus.group.created`                 | group       | `change`                                           | There is a new group                                                                                                                                         |
| `org.janus.group.updated`                 | group       | `change`, `changes`                                | The group changed, which includes to let another system decide who is in it                                                                                  |
| `org.janus.group.deleted`                 | group       | `change`                                           | The group is gone, and nobody has a role because of it anymore                                                                                               |
| `org.janus.group.role-given`              | group       | `roleId`                                           | Everybody in the group has a role more                                                                                                                       |
| `org.janus.group.role-taken`              | group       | `roleId`                                           | Nobody has the role because of the group anymore                                                                                                             |
| `org.janus.group-member.created`          | user        | `groupId`, `change`                                | The user is in a group, and has its roles                                                                                                                    |
| `org.janus.group-member.deleted`          | user        | `groupId`, `change`                                | The user is not in the group anymore                                                                                                                         |
| `org.janus.oauth-client.created`          | application | `clientId`, `change`                               | There is a new application                                                                                                                                   |
| `org.janus.oauth-client.updated`          | application | `clientId`, `change`, `changes`                    | The settings of the application changed, which includes to turn it on or off                                                                                 |
| `org.janus.oauth-client.deleted`          | application | `clientId`, `change`                               | The application is gone, and none of its tokens works anymore                                                                                                |
| `org.janus.oauth-client.secret-added`     | application | `secretId`                                         | The application has a new secret                                                                                                                             |
| `org.janus.oauth-client.secret-removed`   | application | `secretId`                                         | A secret of the application does not work anymore                                                                                                            |
| `org.janus.command-result.completed`      | command     | `commandId`, `source`, `command`, `resultId`       | Janus did what an application asked for in a [message](COMMANDS.md)                                                                                          |
| `org.janus.command-result.refused`        | command     | `commandId`, `source`, `command`, `code`, `reason` | Janus did not do it, and says why                                                                                                                            |
| `org.janus.signing-key.created`           | key (`kid`) |                                                    | There is a new key, which does not sign yet: read the JWKS again                                                                                             |
| `org.janus.signing-key.revoked`           | key (`kid`) |                                                    | Do not accept the tokens of this key anymore: read the JWKS again                                                                                            |

Each topic that has a `state` also has an event of the type `org.janus.<kind>.snapshot`, which only says how a record
is.

These only concern Janus itself. They are in the [audit log](AUDIT.md) and in the metrics, and go to no topic:

| Type                              | Subject | What happened                                                                                     |
|-----------------------------------|---------|---------------------------------------------------------------------------------------------------|
| `org.janus.audit-log.exported`    | user    | The user took records of the audit log away                                                       |
| `org.janus.dead-letter.found`     | letters | Something could not be delivered, and the [operators](DEAD_LETTERS.md#who-gets-to-know) were told |
| `org.janus.dead-letter.resent`    | letter  | An operator sent something that could not be delivered again                                      |
| `org.janus.dead-letter.discarded` | letter  | An operator threw something that could not be delivered away                                      |
| `org.janus.retention.updated`     | history | An operator changed [how long](RETENTION.md) Janus remembers something                            |
| `org.janus.job.updated`           | job     | An operator paused a [job](JOBS.md), went on with it, or changed when it runs                     |
| `org.janus.job.requested`         | job     | An operator started a job                                                                         |
| `org.janus.job.failed`            | job     | A job failed, or the instance that ran it is gone                                                 |

Nothing happens at the moment when a role assignment or a permission expires, so no event tells about it. Who keeps
permissions for a while should keep them for minutes, not for days.

## What you can count on

- **No event is lost.** An event is written in the same transaction as the change that it tells about. While Kafka is
  out the events wait in the database, and everything else goes on.
- **An event may come twice.** Janus notes that it went after Kafka confirms it, and the application may stop between
  the two. Keep the `id` of the events that you handled for a while, or do things that give the same result when they
  happen twice.
- **The events about a subject come in order** in each topic. They have the same key, so they are in the same partition.
  There is no order between topics: the role that a user got may come before the user.
- **A topic with a problem does not stop the others.** Its events wait, and go again every half a minute.
- **New types will come.** Ignore the ones that you do not know. The names and the fields of the ones above only change
  in a new major version.

## See what went

`GET /v1/outbox` lists the events for who has the permission `outbox:read`: the ones that wait (`status=WAITING`), the
ones that Kafka took (`SENT`), and the ones that it never will (`REFUSED`), which also are
[dead letters](DEAD_LETTERS.md). They stay for 30 days, or [as long as you say](RETENTION.md).

| Request                                                             | What it finds                                      |
|---------------------------------------------------------------------|----------------------------------------------------|
| `GET /v1/outbox?subject=4f1c…&orders=occurredAt:asc`                | Everything that other systems heard about somebody |
| `GET /v1/outbox?type=user.&type_match=STARTS_WITH`                  | The events about users. [All filters](LISTS.md)    |
| `GET /v1/outbox?status=WAITING&occurredAt_max=2030-01-01T10:00:00Z` | What waits for longer than it should               |
| `GET /v1/outbox/{id}`                                               | One event with what it says                        |

What Janus tells the [system that reaches the users](NOTIFICATIONS.md) is here too, but never what it says: it has links
that reset passwords. Janus keeps that encrypted, and only until Kafka has it.

## See them in Kafka

```bash
kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic janus.user --from-beginning
```

In development mode Kafka starts by itself with Docker, the events are on, and the Dev UI
(`http://localhost:8080/q/dev-ui`) shows the topics.
