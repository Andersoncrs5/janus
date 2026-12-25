# Login with Google, GitHub and others

People may get in with an account that they have at another system: Google, Microsoft, Apple, Facebook, GitHub, GitLab,
LinkedIn, Discord, X, or anything else that speaks OpenID Connect, such as the Keycloak or the Okta of a company.

The applications that use Janus have nothing to do for this. They send their users to Janus as always, and it is Janus
that offers the buttons.

## Turn one on

1. Register Janus at the provider. It asks for a redirect address (or "callback URL"), which is
   `{JANUS_ISSUER}/login/with/{provider}/callback`.
2. Put the id and the secret that it gives in the settings of Janus, and start it again.

| Provider  | Redirect address                  | What to watch out for there                                                                                                                                                                    |
|-----------|-----------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Google    | `…/login/with/google/callback`    | Until the consent screen is published, only the people on its list of test users get in                                                                                                        |
| Microsoft | `…/login/with/microsoft/callback` | Choose which accounts may log in, and say the same in `MICROSOFT_TENANT`. The secret stops working after two years at most                                                                     |
| Apple     | `…/login/with/apple/callback`     | Needs a paid account, a "Services ID" and a domain with HTTPS: `localhost` does not work. Register the domain that sends the e-mails of Janus too, or who hides their e-mail does not get them |
| Facebook  | `…/login/with/facebook/callback`  | Until the app is live, only the people who have a role in it get in                                                                                                                            |
| GitHub    | `…/login/with/github/callback`    | Register an OAuth app, not a GitHub App                                                                                                                                                        |
| GitLab    | `…/login/with/gitlab/callback`    | Keep "Confidential" checked, with the scopes `openid`, `email` and `profile`                                                                                                                   |
| LinkedIn  | `…/login/with/linkedin/callback`  | Ask for the product "Sign In with LinkedIn using OpenID Connect"                                                                                                                               |
| Discord   | `…/login/with/discord/callback`   | Nothing else                                                                                                                                                                                   |
| X         | `…/login/with/x/callback`         | Turn on "Request email from users", or nobody new gets in, because an account here needs an e-mail                                                                                             |
| Any other | `…/login/with/{name}/callback`    | `{name}` is what you chose in the settings, in small letters                                                                                                                                   |

The names of the settings, and where each provider registers applications, are in
[Configuration](CONFIGURATION.md#logins-at-other-systems). Janus does not start with half of the settings of a provider,
and writes in the log which ones are missing.

## What happens to who comes back

| Who it is                                        | What happens                                                                                            |
|--------------------------------------------------|---------------------------------------------------------------------------------------------------------|
| Somebody who logged in like this before          | They get in, even if their e-mail there is another one now                                              |
| Somebody new                                     | They get an account, if the [registration](CONFIGURATION.md) is open and the provider says their e-mail |
| Somebody whose e-mail belongs to an account here | They do **not** get in. They log in as always, and then add the login at `/account/logins`              |
| Somebody with a second factor here               | Janus asks for the code, as it does after a password                                                    |
| Somebody whose account is not active             | They do not get in                                                                                      |

Two accounts are never joined because they have the same e-mail. Whoever controls the e-mail at the provider is not
always who has the account here, and some providers do not even check it. Only who is logged in here can add a login.

The e-mail of a new account counts as confirmed when the provider checked it:

| Counts as confirmed                                                                               | Janus sends a link to confirm it                                                    |
|---------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------|
| Google, Apple, GitHub, GitLab, LinkedIn, Discord, X and the systems of your own, when they say so | Microsoft and Facebook, which do not promise that the e-mail belongs to who logs in |

A new account has no password. The user may choose one with "Forgot your password?", and a page that wants to know again
who they are takes them back to the provider.

## In an application

Nothing changes: a button that says "Log in" and goes to `/oauth2/authorize` is enough ([guide](OAUTH.md)). The ID token
has `fed` in `amr` when the user came from another system.

An application may also take its users straight to a provider, past the login page. `continue` is the address of the
authorization request, without the host:

```text
https://id.example.com/login/with/google?continue=%2Foauth2%2Fauthorize%3Fclient_id%3D…
```

`GET /v1/auth/provider` lists the providers that are on, for a page that shows its own buttons:

```json
{
  "data": [
    { "id": "google", "name": "Google", "loginPage": "https://id.example.com/login/with/google" }
  ]
}
```

## Users and operators

| What                             | Page              | API                                                                   |
|----------------------------------|-------------------|-----------------------------------------------------------------------|
| See your logins at other systems | `/account/logins` | `GET /v1/social-login`                                                |
| Add one                          | `/account/logins` |                                                                       |
| Remove one                       | `/account/logins` | `DELETE /v1/social-login/{id}`                                        |
| See the ones of any user         |                   | `GET /v1/social-login/user/{userId}` (`social-logins:read`)           |
| Remove one of any user           |                   | `DELETE /v1/social-login/user/{userId}/{id}` (`social-logins:revoke`) |

To add or remove one takes a login of the last 10 minutes, and the user hears about it by e-mail. A user has 10 at most.

An operator who turns a provider off, by taking its settings away, keeps the logins that people have there. They work
again when the provider is back. Meanwhile the user gets in with the password, and may choose one with a link by e-mail.

## What Janus knows and keeps

Janus asks each provider for the name and the e-mail, and for nothing else. It keeps how the provider calls the user,
which never changes, and the e-mail to show it in the page. The tokens of the provider are used once and forgotten:
Janus cannot do anything there in the name of the user.

The way there and back is protected with `state`, PKCE and `nonce`, as far as the provider knows them, and only works in
the browser where it began, once, for 10 minutes.

## When it does not work

The [audit log](AUDIT.md) has a record `login.refused` for each of these, with the code as its `reason`.

| Code                  | What happened                                                                |
|-----------------------|------------------------------------------------------------------------------|
| `account_exists`      | The e-mail belongs to an account that does not have this login yet           |
| `registration_closed` | Nobody has an account with this login, and `REGISTRATION_ENABLED` is `false` |
| `email_missing`       | The person is new, and the provider did not say an e-mail                    |
| `account_not_active`  | An operator deactivated the user                                             |

The rest never gets as far as an account. The log of the application says why, in a line that begins with
`Nobody can log in with`:

| What the page says                                     | What to look at                                                                                  |
|--------------------------------------------------------|--------------------------------------------------------------------------------------------------|
| The provider shows an error of its own                 | The redirect address there is not the one of Janus, to the letter, or the id is wrong            |
| "… did not say who you are"                            | The secret is wrong or too old, or the clock of the server is                                    |
| "… does not answer now"                                | Janus cannot reach the provider: a firewall, a proxy, or it is out                               |
| "The login took too long, or began in another browser" | More than 10 minutes went by, or the browser does not take cookies, or the page was opened twice |
