# What Janus Accepts

Nothing that comes from outside goes on before somebody looked at it: the bodies of the requests, the filters of the
lists, the forms of the pages and the [commands from Kafka](COMMANDS.md). The [description of the API](../README.md)
has the limits of each field.

## What an answer looks like

Every problem of a request comes at once, by the name of its field, as a 400 in `application/problem+json`:

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "The request has invalid fields",
  "errors": [
    { "field": "email", "message": "must be a well-formed email address" },
    { "field": "fullName", "message": "must not have line breaks or invisible characters" }
  ],
  "traceId": "0af7651916cd43dd8448eb211c80319c",
  "timestamp": "2030-01-01T12:00:00Z"
}
```

## The rules

| What                        | Rule                                                                                                                                    | Why                                                                                      |
|-----------------------------|-----------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------|
| Every text                  | Ends somewhere, and never after the column that keeps it                                                                                | Nobody fills the memory, the database or the log                                         |
| Names, e-mails              | No line breaks, no control characters and nothing that turns the text around. Every letter of every language is fine, and so are emojis | A line break in a name would be a second line in the log, or another header in an e-mail |
| Descriptions                | The same, but with line breaks and tabs                                                                                                 |                                                                                          |
| User names                  | Letters, numbers and `.` `_` `-`                                                                                                        | One with `@` would look like the e-mail address of somebody else                         |
| Slugs                       | Lowercase letters, numbers and single hyphens                                                                                           | They go to tokens, addresses and code                                                    |
| Passwords                   | Up to 128 characters of any kind. How good a new one has to be is in [Security](SECURITY.md)                                            | Hashing a book costs a lot                                                               |
| Lists                       | End somewhere, and nothing in them is empty                                                                                             |                                                                                          |
| Times                       | With a zone, such as `2030-01-01T00:00:00Z`. An end is in the future, but not after 100 years                                           | A number may be seconds or milliseconds                                                  |
| `metadata`, `conditions`    | A text with one JSON object of up to 10 000 characters                                                                                  | The database could not keep anything else                                                |
| Addresses of an application | See [OAuth](OAUTH.md)                                                                                                                   |                                                                                          |
| Filters                     | See [Lists](LISTS.md)                                                                                                                   |                                                                                          |

What a text says does not matter. `<b>Ana</b>` is a name, which is why everything that shows it has to escape it, as the
pages and the e-mails of Janus do.

## JSON

Janus does not guess. These are mistakes, because each of them would do something else than what the sender wants:

- **A field that does not exist**, such as `expiresAT`. The role would never end, and nobody would know.
- **Another type**: `"true"` is no boolean, `1` is no text, and `0` is not the first constant of a list.
- **The same field twice**, or something after the JSON.

Only the credentials of [passkeys](PASSKEYS.md) may have more fields, because each browser adds its own.

## Limits of a request

| What                                       | Limit                                          |
|--------------------------------------------|------------------------------------------------|
| The body                                   | 1 MB                                           |
| The address, with everything after the `?` | 16 KB                                          |
| One field of a form                        | 16 KB                                          |
| How many requests                          | [Per minute](RESILIENCE.md#limits-of-requests) |

## A new field

Tests visit every input of the API, also the ones that do not exist yet. A text or a list without an end, a name that
may have a line break, a time without a limit or a body without `@Valid` breaks the build (`EveryInputTest`,
`InputFitsTheDatabaseTest`). The rules to put on it are in `org.janus.shared.domain.validations`.
