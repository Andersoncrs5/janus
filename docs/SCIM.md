# SCIM

Somebody begins to work at a company. The human resources put them in their system, and that system tells Janus: the
account is there, in the right groups, before the first day. When they leave, the same system says so, and at that
moment every login ends. Nobody has to remember it.

Janus speaks SCIM 2.0 for that ([RFC 7643](https://www.rfc-editor.org/rfc/rfc7643) and
[RFC 7644](https://www.rfc-editor.org/rfc/rfc7644)), as Microsoft Entra ID, Okta, OneLogin, JumpCloud and most systems
of human resources do. This guide connects one of them, and says what it may do.

| Address                             | What it does                                             |
|-------------------------------------|----------------------------------------------------------|
| `/scim/v2/Users`                    | Finds, creates, changes and deletes users                |
| `/scim/v2/Groups`                   | The same with groups, and who is in them                 |
| `/scim/v2/ServiceProviderConfig`    | Which parts of the protocol work here. It needs no token |
| `/scim/v2/ResourceTypes`, `Schemas` | What users and groups have. They need no token either    |

## Connect a system

1. **Create an account only for it,** such as `scim@example.com`. Everything that the system does is in the
   [audit log](AUDIT.md) under this name, and it goes on when a person leaves.
2. **Give the account a role** with `provisioning:read` and `provisioning:write`, and with nothing else.
3. **Create an [API key](API_KEYS.md#create-a-key)** with the same two permissions, logged in as this account. It lasts
   a year at most, and the owner gets an e-mail a week before it ends. If you know from which addresses the system
   calls, put them in `networks`.
4. **Tell the system** where Janus is, `https://id.example.com/scim/v2`, and the key, which it sends as
   `Authorization: Bearer janus_…`.

| System             | Where                                                              | What to put there                                                                                                        |
|--------------------|--------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------|
| Microsoft Entra ID | The application, *Provisioning*, *Automatic*                       | *Tenant URL* is the address, *Secret Token* is the key                                                                   |
| Okta               | The application, *Provisioning*, *Integration*, with *HTTP Header* | *Base URL* is the address, *Unique identifier field* is `userName`, *Authorization* is the key                           |
| Your own           | [Any library of SCIM 2.0](https://scim.cloud), or curl             | The key, or the token of an [application](OAUTH.md) that may use `provisioning:read` and `provisioning:write` for itself |

A large company sends many requests at the first time. Janus answers 429 with `Retry-After` when they are too many,
and these systems wait and go on. To let it go faster, put the address of the system in `RATE_LIMIT_EXEMPT`
([why](RESILIENCE.md#limits-of-requests)).

## Try it

```bash
curl https://id.example.com/scim/v2/Users \
  -H "Authorization: Bearer $KEY" \
  -H "Content-Type: application/scim+json" \
  -d '{
        "schemas": ["urn:ietf:params:scim:schemas:core:2.0:User"],
        "userName": "ana@example.com",
        "externalId": "00u1a2b3",
        "name": { "givenName": "Ana", "familyName": "Souza" },
        "emails": [{ "value": "ana@example.com", "primary": true }],
        "active": true
      }'
```

Ana gets an e-mail with a link to choose a password. On her last day:

```bash
curl -X PATCH https://id.example.com/scim/v2/Users/9b2e3a52-0d2f-4a8e-9d52-3f0a1c7b6e21 \
  -H "Authorization: Bearer $KEY" \
  -H "Content-Type: application/scim+json" \
  -d '{
        "schemas": ["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
        "Operations": [{ "op": "replace", "path": "active", "value": false }]
      }'
```

All her sessions end, her API keys stop, and the applications that use Janus hear about it, through the
[events](EVENTS.md) and through the [logout](OAUTH.md) of OpenID Connect.

## Users

| Attribute                                         | In Janus                                                                                                        |
|---------------------------------------------------|-----------------------------------------------------------------------------------------------------------------|
| `userName`                                        | How the other system calls the user. Janus only keeps it for that system: people log in with the e-mail         |
| `emails`                                          | The e-mail of the account. There is one: the `primary` one, or the first. Without any, `userName` has to be one |
| `displayName`, `name.formatted`                   | The full name of the account. When only `givenName` or `familyName` changes, the two of them                    |
| `active`                                          | Whether the user may log in                                                                                     |
| `password`                                        | The password, with the same rules as for everybody. Nobody can read it. Without it, the user gets a link        |
| `externalId`, `name.givenName`, `name.familyName` | Kept for the other system                                                                                       |
| `groups`                                          | The groups of the other system where the user is. To change them, change the group                              |

- **Who was here before.** The system finds every user of Janus, by the e-mail as `userName`. So it takes over the ones
  who had an account before it came, and does not create them again.
- **The e-mail is not proved.** A user confirms it with the link, as everybody does. When the other system gives out
  the addresses itself, `SCIM_TRUSTED_EMAILS=true` takes them as confirmed, and no confirmation goes out. Do not turn
  it on for a system where people write their own address: with the address of somebody else they would get what
  belongs to that address in your applications.
- **`DELETE` closes the account.** Most systems only send `active: false`, and delete weeks later. Janus forgets who a
  deleted user was after thirty days (`ERASE_DELETED_USERS_AFTER`).
- **What Janus has no place for,** such as `title`, `phoneNumbers` or the `manager`, is ignored. The answer shows what
  was kept.

## Groups

The other system says who is in a group. Somebody at Janus says what the group gives:

1. The system creates the group with `POST /scim/v2/Groups`. It gives nothing yet.
2. An operator gives it roles, once, with `PUT /v1/group/{id}/role/{roleId}`.
3. From then on, who comes into the group has the roles at once, and who leaves loses them.

The system sees only its own groups. To hand one over that already exists, an operator with `groups:update` sends
`{"isProvisioned": true}` to `PATCH /v1/group/{id}`. Then only the other system changes who is in it
([groups in Janus](ACCESS.md#groups)). Members are users: a group cannot be in another one.

A `PATCH` of a group answers 204, because a group may have thousands of members. With `attributes` or
`excludedAttributes` in the address it answers with the group.

## Search

`filter`, `sortBy`, `sortOrder`, `startIndex`, `count`, `attributes` and `excludedAttributes` work as in the RFC:

```http
GET /scim/v2/Users?filter=userName eq "ana@example.com"
GET /scim/v2/Users?filter=active eq false and meta.lastModified gt "2030-01-01T00:00:00Z"&sortBy=userName
GET /scim/v2/Groups?filter=members[value eq "9b2e3a52-0d2f-4a8e-9d52-3f0a1c7b6e21"]&excludedAttributes=members
```

- All operators are there: `eq ne co sw ew gt ge lt le pr`, with `and`, `or`, `not`, parentheses and `[ ]`. Capital
  letters only matter in `id`, `externalId` and other ids.
- An `id` can only be equal or not. `$ref` and `meta.location` cannot be searched.
- A page has 100 resources, and 200 at most. `count=0` only counts.
- `userName`, `externalId`, `id` and the e-mail use an index. `co` and `ew` read all users.

## What the system may not do

A key in the wrong hands should not be a way to everything:

| It may not                                                             | Because                                                                                                       |
|------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------|
| Change its own account, or put it in a group                           | The key would give itself what the group gives                                                                |
| Change the password, the e-mail or the name of who may do more than it | It could log in as them. What they may do because of its own groups does not count, because it gave them that |
| End the access of an administrator or a master                         | Nobody could undo it. It may end the access of everybody else, whatever they may do                           |
| Give a role                                                            | It only fills the groups. Who decides about roles needs `groups:manage-roles`                                 |

All of these answer 403. The key itself never creates another key, and a [login](SECURITY.md) with it is not possible.

## Two systems at once

Everybody with `provisioning:write` works with the same users and the same groups, and an `externalId` belongs to one
user. Two systems that look after different people get along, but not two that look after the same.

To not undo what somebody else did, send the `ETag` of the last answer in `If-Match`. When the resource changed in the
meantime, the answer is 412.

## When something is wrong

Errors have the form of the protocol:

```json
{
  "schemas": ["urn:ietf:params:scim:api:messages:2.0:Error"],
  "status": "409",
  "scimType": "uniqueness",
  "detail": "Another user has this userName"
}
```

| Answer              | What it means                                                                                            |
|---------------------|----------------------------------------------------------------------------------------------------------|
| 400 `invalidFilter` | The filter is not one, or is about something that cannot be searched                                     |
| 400 `invalidPath`   | The `path` of an operation, or `sortBy`, is not one                                                      |
| 400 `invalidSyntax` | The body is not JSON, or has no `Operations`                                                             |
| 400 `invalidValue`  | A value is not what it should be: the `detail` says which one. A password that is too simple is here too |
| 400 `mutability`    | Nobody may change this, such as `id` or `groups`                                                         |
| 400 `noTarget`      | The operation changes something that is not there                                                        |
| 401                 | The key is wrong, expired or revoked, or its account is not active                                       |
| 403                 | The key has not the permission, or the user is [one of these](#what-the-system-may-not-do)               |
| 404                 | There is no such resource. A group that nobody gave to the system is not there either                    |
| 409 `uniqueness`    | Another user or group has this name, this e-mail or this `externalId`                                    |
| 412                 | Somebody else changed it since the version in `If-Match`                                                 |

`GET /v1/request-log?path=/scim/&path_match=STARTS_WITH` shows what the system asked for and what it got, and
`GET /v1/audit-log?actorId={its account}` what changed because of it.

## What is not here

`/Bulk`, `/Me`, `POST /.search` and the enterprise extension. `ServiceProviderConfig` says so to the
systems, and the ones above do not need them.
