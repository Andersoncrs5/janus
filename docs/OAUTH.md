# Applications: OAuth 2.0 and OpenID Connect

Janus logs users in for other applications, and gives tokens to systems that work without a user. It speaks OAuth 2.0
and OpenID Connect, so an application needs no code of Janus: any library for OpenID Connect finds everything it needs
at `https://id.example.com/.well-known/openid-configuration`.

This guide shows how to register an application, log its users in, use tokens in an API, and log users out. `$TOKEN`
is the access token of an operator, and `https://id.example.com` is the address of Janus.

Do you start with a new application? [This guide](FIRST_APPLICATION.md) has one that runs.

## Which one to use

| What you have                                      | Type           | Grant types                                        |
|----------------------------------------------------|----------------|----------------------------------------------------|
| A web application with a server                    | `CONFIDENTIAL` | `AUTHORIZATION_CODE`, and `REFRESH_TOKEN` to go on |
| An application in the browser or on the phone      | `PUBLIC`       | `AUTHORIZATION_CODE`, and `REFRESH_TOKEN` to go on |
| A system that works by itself                      | `CONFIDENTIAL` | `CLIENT_CREDENTIALS`                               |
| An API that asks Janus whether a token still works | `CONFIDENTIAL` | `CLIENT_CREDENTIALS`, without scopes               |

A program that works for one operator, and only uses the API of Janus, is better off with an [API key](API_KEYS.md).

## Register an application

Operators with the permission `oauth-clients:create` register applications, and need a login of the last 10 minutes:

```bash
curl https://id.example.com/v1/oauth-client \
  -H "Authorization: Bearer $TOKEN" \
  -H "Idempotency-Key: $(uuidgen)" \
  -H "Content-Type: application/json" \
  -d '{
        "clientId": "shop",
        "name": "Coffee Shop",
        "type": "CONFIDENTIAL",
        "grantTypes": ["AUTHORIZATION_CODE", "REFRESH_TOKEN"],
        "scopes": ["openid", "profile", "email", "orders:read"],
        "audiences": ["https://orders.example.com"],
        "redirectUris": ["https://shop.example.com/callback"],
        "postLogoutRedirectUris": ["https://shop.example.com/bye"],
        "backchannelLogoutUri": "https://shop.example.com/logged-out"
      }'
```

| Field                                | What it is                                                                              |
|--------------------------------------|-----------------------------------------------------------------------------------------|
| `clientId`                           | Who the application is, for ever. Janus chooses one when it is missing                  |
| `name`                               | What users read when they log in                                                        |
| `scopes`                             | What it may ask for: scopes of OpenID Connect, and permissions of Janus by their slug   |
| `audiences`                          | The APIs that its tokens are for. The first one is for who does not choose              |
| `redirectUris`                       | Where the browser returns to after a login, compared letter by letter                   |
| `postLogoutRedirectUris`             | Where the browser returns to after a logout                                             |
| `backchannelLogoutUri`               | Where Janus tells the server of the application that a login is over                    |
| `homePage`, `privacyPolicy`, `terms` | Pages that users can read before they decide                                            |
| `requiresPkce`                       | `false` only for an old library that does not know PKCE. Never for a public application |
| `isTrusted`                          | `true` for an application of the house: nobody asks the users what it may know          |

The answer has the secret in `data.clientSecret`, **only once**: Janus keeps a hash. Put it where the server keeps its
secrets. A public application has none, because everybody could read it there.

To change the secret, add another one at `POST /v1/oauth-client/{id}/secret`, give it to the application, and remove
the old one at `DELETE /v1/oauth-client/{id}/secret/{secretId}`. Both work in between, so nothing stops.

### What an application may do in your APIs

Permissions are free names, so Janus also keeps the ones of your own APIs. Create `orders:read` before you register the
application that asks for it, and give it to the roles of the users who may see orders:

```bash
curl https://id.example.com/v1/permission \
  -H "Authorization: Bearer $TOKEN" \
  -H "Idempotency-Key: $(uuidgen)" \
  -H "Content-Type: application/json" \
  -d '{
        "name": "See orders",
        "slug": "orders:read",
        "module": "SHOP",
        "resource": "ORDER",
        "action": "read"
      }'
```

## Log users in

Use a library, such as [openid-client](https://github.com/panva/openid-client) for Node.js, Spring Security, or the
`quarkus-oidc` extension. With Quarkus this is all:

```properties
quarkus.oidc.auth-server-url=https://id.example.com
quarkus.oidc.client-id=shop
quarkus.oidc.credentials.secret=${SHOP_SECRET}
quarkus.oidc.application-type=web-app
quarkus.oidc.authentication.pkce-required=true
quarkus.oidc.authentication.scopes=profile,email
```

What the library does:

1. It sends the browser to `/oauth2/authorize`. The user logs in there, with everything that Janus offers, such as
   passkeys, and decides what the application may know.
2. The browser returns with a code. It works once, for one minute.
3. The server changes the code for tokens at `/oauth2/token`, with its secret and the PKCE verifier.

These parameters of `/oauth2/authorize` change what the user sees:

| Parameter       | What it does                                                                                                                                                                           |
|-----------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `prompt`        | `none` never shows a page, `login` asks for another login, `consent` asks again what the application may do, `select_account` lets the user choose, `create` starts with a new account |
| `max_age`       | How many seconds ago the last login may be                                                                                                                                             |
| `acr_values`    | `urn:janus:acr:2fa` asks for two factors                                                                                                                                               |
| `login_hint`    | The e-mail that Janus fills in                                                                                                                                                         |
| `id_token_hint` | An ID token that the application got before. Nobody else may log in than its user                                                                                                      |
| `resource`      | Which of the `audiences` the token is for                                                                                                                                              |
| `response_mode` | `query`, `fragment` or `form_post`                                                                                                                                                     |

The scopes decide what the application gets:

| Scope                       | What it gives                                                                                 |
|-----------------------------|-----------------------------------------------------------------------------------------------|
| `openid`                    | An ID token, which says who logged in, when and how (`sub`, `auth_time`, `amr`, `acr`, `sid`) |
| `profile`, `email`, `roles` | The name, the e-mail and the roles, in the ID token and at `/oauth2/userinfo`                 |
| `offline_access`            | Refresh tokens that go on after the user logs out, for 180 days at most                       |
| A permission                | The permission in the access token, only when the user has it too                             |

Recognize a user by `sub`, which never changes. An e-mail may change, and only counts when `email_verified` is true.

### Go on after 15 minutes

An access token works for 15 minutes. With `REFRESH_TOKEN` the application gets a refresh token too, and changes it
for new tokens at `/oauth2/token`. **Each refresh token works once**: store the new one before you use anything else.
When an old one comes back more than 30 seconds later, Janus takes it for stolen and ends everything that came from
that login.

## Tokens for a system

```bash
curl https://id.example.com/oauth2/token \
  -u "billing:$SECRET" \
  -d grant_type=client_credentials \
  -d scope=orders:read
```

The token does what the scopes say, and is for one API. To use the API of Janus itself, register the audience `janus`
and the permissions that the system needs. An operator never gives an application more than they may do themselves.

## Check a token in an API

An API gets the access token in `Authorization: Bearer` and checks it by itself, with the public keys of
`/.well-known/jwks.json`. All of this has to be right:

| What      | Value                                                                                   |
|-----------|-----------------------------------------------------------------------------------------|
| Signature | `RS256`, by the key that the header `kid` names. Load the keys again for an unknown one |
| `typ`     | `at+jwt` in the header, so that nobody uses an ID token here                            |
| `iss`     | `https://id.example.com`                                                                |
| `aud`     | The API itself                                                                          |
| `exp`     | In the future                                                                           |
| `scope`   | Has what the request needs                                                              |

`sub` is the user, or the application itself when it has no user (then it is the same as `client_id`).

A token that is checked like this works until it expires, even when the user logs out before. An API that cannot
accept that asks Janus each time:

```bash
curl https://id.example.com/oauth2/introspect -u "orders-api:$SECRET" -d token=$ACCESS_TOKEN
```

The answer is `{"active": false}`, or everything that the token says with the scopes that count now. Only the
application that got the token and the API that it is for hear more than `false`. So register the API as an
application whose `clientId` is the audience that the others use.

## Log users out

- **From the application:** send the browser to `/oauth2/logout` with `id_token_hint`, `post_logout_redirect_uri` and
  `state`. Janus ends the login, and the browser returns to the application. Without the ID token Janus asks the user
  first.
- **From anywhere else:** the user logs out in Janus or in another application, changes the password, loses the
  account, or takes the access away. Then Janus sends a `logout_token` to the `backchannelLogoutUri`, within seconds.
  Check it like an ID token, but with `typ` `logout+jwt`, and end the login with that `sid`. Answer 200, or Janus
  tries again for a day.
- **Only the tokens:** `/oauth2/revoke` ends everything that came from one login in the application. The user stays
  logged in at Janus.

## When something goes wrong

| What happens                                              | Why                                                                                                                                                  |
|-----------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------|
| The browser stays on a page of Janus: "That did not work" | Janus does not know the `client_id`, or the `redirect_uri` is not registered letter by letter. Nobody is sent to an address that Janus does not know |
| `invalid_client`                                          | The secret is wrong or removed, or the application is turned off                                                                                     |
| `invalid_grant`                                           | The code or the refresh token is over, was used before, or is of another application                                                                 |
| `invalid_scope`                                           | The application asks for a scope that is not registered                                                                                              |
| `invalid_target`                                          | The `resource` is not one of the `audiences`                                                                                                         |
| `login_required`                                          | With `prompt=none`: nobody is logged in, or somebody else is                                                                                         |
| `consent_required`                                        | With `prompt=none`: the user has to decide something first                                                                                           |
| `unmet_authentication_requirements`                       | The application wants two factors, and the user has only one                                                                                         |

What applications and operators do is in the [audit log](AUDIT.md), with the application that did it.

## What was decided, and why

- **Only the authorization code, with PKCE.** The implicit and the password grants show tokens or passwords where they
  do not belong (RFC 9700).
- **No application acts for a user in the API of Janus.** An application that could change passwords or roles would be
  as good as its users. Users log in to Janus itself for that.
- **Nobody gives more than they have.** The access token has a permission only when the application registered it,
  asked for it, the user allowed it, and the user has it at that moment.
- **No front-channel logout.** Browsers block the cookies that it needs.
