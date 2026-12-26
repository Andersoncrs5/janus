# Who May Do What

An application that uses Janus has no tables of users, roles and permissions of its own
([this one](FIRST_APPLICATION.md), for example). It asks Janus. There are three ways, from the simplest to the one with
the most control:

| Way                                                        | Good for                                                        |
|------------------------------------------------------------|-----------------------------------------------------------------|
| [A gateway asks](#let-the-gateway-ask) before each request | Applications that you do not want to change, in any language    |
| [The application asks](#ask-in-the-application)            | Decisions inside of the application, such as a button to show   |
| [The token says it](OAUTH.md#check-a-token-in-an-api)      | APIs with many requests, that accept an answer some minutes old |

The first two give the answer of this moment: a role that somebody took away, a user who was turned off and a session
that ended count from the next request on.

## Prepare the permissions

A permission is a name such as `orders:read`. Create it once, put it in a role, and give the role to users:

```bash
curl https://id.example.com/v1/permission \
  -H "Authorization: Bearer $OPERATOR_TOKEN" -H "Content-Type: application/json" -H "Idempotency-Key: $(uuidgen)" \
  -d '{"name": "View Orders", "slug": "orders:read", "module": "shop", "resource": "orders", "action": "read",
       "riskLevel": "LOW", "isActive": true}'
```

`POST /v1/role`, `/v1/role-permission` and `/v1/user-role` do the rest.

### Groups

With many users, give the roles to a group and not to each person. A role is about what one may do, a group about who
the people are: everybody in "Finance" has `invoices` and `reports`, and who leaves the group loses both.

| Request                               | What it does                                                          | Permission                       |
|---------------------------------------|-----------------------------------------------------------------------|----------------------------------|
| `POST /v1/group`                      | Creates one. It has nobody and gives nothing at first                 | `groups:create`                  |
| `GET /v1/group`, `GET /v1/group/{id}` | Shows them. `memberId` and `roleId` find those of a user or of a role | `groups:read`                    |
| `PUT /v1/group/{id}/role/{roleId}`    | Gives a role to everybody in it, `DELETE` takes it                    | `groups:manage-roles`            |
| `PUT /v1/group/{id}/member/{userId}`  | Adds a user, `DELETE` takes the user out                              | `groups:manage-members`          |
| `PATCH /v1/group/{id}`, `DELETE`      | Changes it, or takes its roles from everybody at once                 | `groups:update`, `groups:delete` |

A role counts the same wherever it comes from, and a permission that one of them denies stays denied. The rules are
those of the roles of one user: nobody gives more than they have themselves, only a master gives the administrator role,
nobody gives the master role, and nobody adds themselves to a group or gives roles to a group where they are.

With `isProvisioned` another system decides who is in the group, through [SCIM](SCIM.md), and operators only decide
which roles it gives.

## Let the gateway ask

`GET /v1/access/verify` answers with the status, and gateways need nothing else:

| Parameter    | What it asks for                                                                                 |
|--------------|--------------------------------------------------------------------------------------------------|
| `permission` | The slug of a permission. May come many times                                                    |
| `role`       | The slug of a role. May come many times                                                          |
| `match`      | `ALL` (when it is not there) needs everything, `ANY` is happy with one of them                   |
| `audience`   | Your API, when the tokens are for it and not for Janus. See [below](#tokens-that-are-for-an-api) |

| Status | What it means                                                                                                            |
|--------|--------------------------------------------------------------------------------------------------------------------------|
| 204    | Let the request in                                                                                                       |
| 400    | The question is not right, for example a parameter with a wrong name. Nobody gets in by mistake                          |
| 401    | There is no token, it is not good anymore, or a role waits for a login with a second factor (`WWW-Authenticate` says it) |
| 403    | The token is good, but something is missing. `detail` says what                                                          |

Without `permission` and `role` it only checks the token. The answer 204 says who it is:

| Header                 | Value                                                                                               |
|------------------------|-----------------------------------------------------------------------------------------------------|
| `X-Janus-Subject`      | The user, or the application that acts for itself                                                   |
| `X-Janus-Subject-Type` | `SESSION` (a person), `API_KEY`, `APPLICATION` or `DELEGATED` (an application that acts for a user) |
| `X-Janus-Application`  | The application, if there is one                                                                    |
| `X-Janus-Operator`     | The operator who [acts as the user](IMPERSONATION.md), if there is one                              |
| `X-Janus-Roles`        | The roles, separated by commas                                                                      |

Let only the gateway reach the application. Otherwise anybody could write these headers. The gateway sends the requests
of many people, so put its address in `RATE_LIMIT_EXEMPT` ([why](RESILIENCE.md#limits-of-requests)).

### nginx

```nginx
location = /_janus {
    internal;
    proxy_pass https://id.example.com/v1/access/verify$janus_question;
    proxy_pass_request_body off;
    proxy_set_header Content-Length "";
}

location /orders {
    set $janus_question "?permission=orders:read";
    auth_request /_janus;

    auth_request_set $subject $upstream_http_x_janus_subject;
    auth_request_set $roles $upstream_http_x_janus_roles;
    proxy_set_header X-Janus-Subject $subject;
    proxy_set_header X-Janus-Roles $roles;

    proxy_pass http://orders;
}
```

### Traefik

```yaml
http:
  middlewares:
    may-read-orders:
      forwardAuth:
        address: https://id.example.com/v1/access/verify?permission=orders:read
        authResponseHeaders: [X-Janus-Subject, X-Janus-Roles]
```

## Ask in the application

With the token or the key of the user:

```bash
curl https://id.example.com/v1/access/me -H "Authorization: Bearer $TOKEN"
```

```json
{
  "data": {
    "type": "SESSION",
    "id": "5b0c2a34-6f51-4d1c-8f0e-0d4a0f7b7d11",
    "applicationId": null,
    "credentialId": "8d2c0b1e-3f0d-4b52-9d6e-2a1f3f7f9c55",
    "operatorId": null,
    "roles": ["support", "user"],
    "permissions": ["orders:read"],
    "secondFactorMissing": false,
    "loggedInAt": "2026-12-24T14:32:05.123456Z",
    "expiresAt": "2026-12-24T14:47:05Z"
  }
}
```

`POST /v1/access/check` answers a question, for each role and each permission. It is a `POST` that changes nothing, so
it needs no `Idempotency-Key`:

```bash
curl https://id.example.com/v1/access/check \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"roles": ["support"], "permissions": ["orders:read", "orders:cancel"], "match": "ALL"}'
```

```json
{
  "data": {
    "allowed": false,
    "roles": {"support": true},
    "permissions": {"orders:cancel": false, "orders:read": true}
  }
}
```

### About any user

A system that has no token of the user, such as a job that works at night, asks with its own token or key. It needs the
permission `access:read`:

| Request                               | Answer                                                                                        |
|---------------------------------------|-----------------------------------------------------------------------------------------------|
| `GET /v1/access/user/{userId}`        | The roles, the permissions, and which role gives or takes each permission. 404 for a stranger |
| `POST /v1/access/user/{userId}/check` | The same as `/v1/access/check`                                                                |

A user who is not active has no roles and no permissions here.

## Tokens that are for an API

The token that an application gets with [OAuth](OAUTH.md) says who it is for. Your API must refuse the ones for others,
because another application could show it a token that the user gave to that one. So the question has to say which API
asks:

```bash
curl "https://id.example.com/v1/access/verify?audience=orders-api&permission=orders:read" \
  -H "Authorization: Bearer $TOKEN"
```

Such a token only has the permissions that the application asked for as scopes and that the user has, and the roles only
with the scope `roles`. Without `audience` only the tokens of Janus itself are good: the ones of `/v1/auth/login`, and
the ones that an application got for the audience `janus`. API keys have no audience and work with any.

## Permissions with a condition

A role may give a permission only under a condition (`conditions`). None of the answers above counts it, because nobody
said what the request is about. A condition that denies always counts.
