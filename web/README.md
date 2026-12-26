# Web

The console for the browser: where operators manage users, roles, groups and applications, and read what happened,
without writing a request. **There is nothing here yet.**

People already have pages for logging in, their account, their applications and their data. They come from the
[API](../api/README.md#pages), so that every application can send its users to them.

## When somebody starts

- Everything that it needs is there: the [API](../api/README.md) has an endpoint for all of it, and
  `http://localhost:8080/q/openapi` describes it for tools that generate a client.
- It is a front-end of Janus itself, so it logs in at [`/v1/auth`](../api/README.md#for-people), with passkeys too. The
  tokens that other applications get with OpenID Connect do nothing in the API of Janus
  ([why](../api/docs/OAUTH.md#what-was-decided-and-why)).
- Put its address in [`FRONT_URL`](../api/docs/CONFIGURATION.md), or the browser does not let it call the API.
- Its image goes to [`ops/docker/web`](../ops/docker), and its checks into the [workflow](../.github/workflows/ci.yml).
