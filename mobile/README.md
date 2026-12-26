# Mobile

The application for the phone: approve a login with one touch, see where you are logged in, and throw out a device that
you lost. **There is nothing here yet.**

## When somebody starts

- People log in through the browser of the phone, and never write their password into the application. That is
  [OpenID Connect](../api/docs/OAUTH.md) with a `PUBLIC` client and PKCE.
- The phone is a [device](../api/docs/DEVICES.md): it says who it is with `X-Device-Token`, and its owner can trust it or
  throw it out.
- Messages for the phone are already there. Janus writes them to the topic for push notifications, for
  [the system that sends them](../api/docs/NOTIFICATIONS.md).
- Its checks go into the [workflow](../.github/workflows/ci.yml).
