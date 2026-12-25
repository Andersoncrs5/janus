# API keys

A program that uses Janus by itself, such as a payroll that creates users every night, has nobody to type a password. An
operator gives it an API key: a long secret that acts for the operator, but only does what the operator chose for it.

This guide shows how to create a key, use it, change it for another one, and what to do when somebody else gets it.

## Which one to use

| Who needs access                         | What to use                                                             |
|------------------------------------------|-------------------------------------------------------------------------|
| A person, in a page or in an application | A login, with a password or a [passkey](PASSKEYS.md)                    |
| A program that works for one operator    | An API key. It stops with the operator: no account, no key              |
| A page that anybody can open             | Never a key: everything that a page has can be read by whoever opens it |

## Create a key

Whoever has the permission `api-keys:create` creates keys for themselves, and needs a login of the last 10 minutes to do
it:

```bash
curl https://id.example.com/v1/api-key \
  -H "Authorization: Bearer $TOKEN" \
  -H "Idempotency-Key: $(uuidgen)" \
  -H "Content-Type: application/json" \
  -d '{
        "name": "Payroll",
        "permissions": ["users:read", "users:create"],
        "networks": ["203.0.113.0/24"],
        "expiresAt": "2030-06-30T00:00:00Z"
      }'
```

| Field         | Needed | What it is                                                                                                            |
|---------------|--------|-----------------------------------------------------------------------------------------------------------------------|
| `name`        | yes    | How you recognize the key, for example the name of the program that uses it                                           |
| `permissions` | yes    | What the key may do. You can only give what you may do yourself                                                       |
| `networks`    | no     | Addresses, such as `203.0.113.7`, and networks, such as `203.0.113.0/24`, from which it works. Everywhere, without it |
| `expiresAt`   | no     | When it stops working, within a year. 90 days from now, without it                                                    |

The answer has the key in `data.key`. **It is there only once**: Janus keeps a hash, which is not enough to use the key
or to get it back. Put it where the program keeps its secrets, never in the code.

## Use a key

The key goes in the header `X-API-Key`, in the place of the login:

```bash
curl https://id.example.com/v1/user -H "X-API-Key: $KEY"
```

Some systems, such as the ones that speak [SCIM](SCIM.md), only know how to send a token. For them,
`Authorization: Bearer janus_…` is the same.

- The key does what it and its owner may do **at that moment**. When the owner loses a permission, so does the key. When
  the account of the owner is not active, the key does not work until it is again.
- A key never does what needs a person: change the password, the e-mail, the second factor, the passkeys or the
  sessions, or create other keys. Those answer 403 too.
- A request that changes something needs its `Idempotency-Key`, as with a login.

| Answer                    | What it means                                                                               |
|---------------------------|---------------------------------------------------------------------------------------------|
| 401 `invalid_api_key`     | It is not a key, it expired, somebody revoked it, or the account of its owner is not active |
| 403 `address_not_allowed` | The program is in a network that the key does not have. The answer says from which address  |
| 403 `forbidden`           | The key, or its owner, may not do that. The answer says which permission it needs           |

## See and revoke them

| Request                      | Who                                | What it does                                                                            |
|------------------------------|------------------------------------|-----------------------------------------------------------------------------------------|
| `GET /v1/api-key/me`         | Everybody, about their own         | Shows the keys, how each one starts, and when and from where it was last used           |
| `DELETE /v1/api-key/me/{id}` | Everybody, about their own         | Revokes a key at once                                                                   |
| `GET /v1/api-key`            | An operator with `api-keys:read`   | Finds the keys of everybody, for example the ones not used since a day (`notUsedSince`) |
| `DELETE /v1/api-key/{id}`    | An operator with `api-keys:revoke` | Revokes the key of a user who can do no more than the operator                          |

## Change a key for another one

Nobody can make a key last longer. A week before one expires its owner gets an e-mail, and other systems get the
[event](EVENTS.md) `org.janus.api-key.expiring`. Then, without stopping the program:

1. Create another key with the same permissions and networks.
2. Put it in the program.
3. Look at `lastUsedAt` of the old one in `GET /v1/api-key/me`. When it stops changing, nobody uses that key anymore.
4. Revoke the old one.

## When somebody else gets a key

1. **Revoke it now**, and only then create another one. A program that stops for a while costs less than a key in the
   wrong hands.
2. See what it did: `GET /v1/audit-log?actorId={the user of the key}` has every change, with the key that made it. The
   [guide of the audit log](AUDIT.md) shows how to look for an address or a day.

A key is easy to find in code, because all of them have the same form: `janus_` and 42 letters and digits, of which the
last 6 check the others. Tools that look for secrets, such as [gitleaks](https://github.com/gitleaks/gitleaks), can use
this rule:

```toml
[[rules]]
id = "janus-api-key"
description = "API key of Janus"
regex = '''\bjanus_[0-9A-Za-z]{42}\b'''
keywords = ["janus_"]
```

## Limits

A user has 25 keys that work at most, and a key lasts a year at most. [All the settings](CONFIGURATION.md#api-keys) of
the keys can be changed. Expired and revoked keys stay in the database for 185 days, to say who they were and where they
were used from, and then they go.
