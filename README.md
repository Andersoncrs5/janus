# Janus

[![Checks](https://github.com/Andersoncrs5/janus/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/Andersoncrs5/janus/actions/workflows/ci.yml)
[![Security](https://github.com/Andersoncrs5/janus/actions/workflows/security.yml/badge.svg?branch=master)](https://github.com/Andersoncrs5/janus/actions/workflows/security.yml)
[![OpenSSF Scorecard](https://api.scorecard.dev/projects/github.com/Andersoncrs5/janus/badge)](https://scorecard.dev/viewer/?uri=github.com/Andersoncrs5/janus)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

Janus is a platform for identity and access that you run yourself. It knows who your users are, lets them in, and says
what each one may do, for all of your applications at once.

You start another application, and somebody asks for a login, a forgotten password, a second factor, roles, and a list
of who did what. With Janus that is done: the application sends people to Janus to log in, and asks Janus what they may
do. It has no table of users and no password of its own. [An example](api/docs/FIRST_APPLICATION.md) shows how little is
left.

The name is the one of the Roman god of doors, who sees who comes in and who goes out.

## What it does

| For                | What they get                                                                                                                                                                                                                                               |
|--------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| People             | One login for everything, with a password, a [passkey](api/docs/PASSKEYS.md), a second factor or an [account somewhere else](api/docs/SOCIAL_LOGIN.md). They see their devices and sessions, and take away or erase [their data](api/docs/PERSONAL_DATA.md) |
| Applications       | [OpenID Connect and OAuth 2.0](api/docs/OAUTH.md) with any library, [answers](api/docs/ACCESS.md) about roles and permissions, and [API keys](api/docs/API_KEYS.md) for programs                                                                            |
| Operators          | Roles, permissions and groups, a signed [audit log](api/docs/AUDIT.md), [support](api/docs/IMPERSONATION.md) without knowing a password, and warnings about unusual logins                                                                                  |
| Other systems      | Users and groups from the human resources with [SCIM 2.0](api/docs/SCIM.md), [events](api/docs/EVENTS.md) and [commands](api/docs/COMMANDS.md) through Kafka, and [messages to send](api/docs/NOTIFICATIONS.md) by e-mail, SMS or push                      |
| Whoever runs Janus | [Metrics, traces, logs, dashboards and alerts](ops/docs/OBSERVABILITY.md) with [what to do](ops/docs/RUNBOOKS.md), [limits, retries and circuit breakers](api/docs/RESILIENCE.md), and many instances at the same time                                      |

## Try it

You need Docker, and nothing else:

```bash
git clone https://github.com/Andersoncrs5/janus.git
cd janus/ops/docker
docker compose up --build --wait
```

| Where                           | What                                                               |
|---------------------------------|--------------------------------------------------------------------|
| <http://localhost:8080/account> | The pages: log in as `admin@janus.local` with `MasterPassword123!` |
| <http://localhost:8080/docs>    | The API, to read and to try                                        |
| <http://localhost:8025>         | The e-mails that Janus sends, which go nowhere else                |

These settings are for looking around. [What to do before other people use it](api/docs/SECURITY.md#before-other-people-use-it)
is a list.

## What is where

```text
janus/
├── api/       the heart: the API, the pages for logging in, and their guides
├── web/       the console for the browser. Not started yet
├── mobile/    the application for the phone. Not started yet
└── ops/       what it takes to build, run and watch all of them
    ├── cicd/            the checks that GitHub runs, which also run on your machine
    ├── docker/          images and Compose files
    ├── k8s/             manifests for Kubernetes
    ├── observability/   dashboards, alerts, and where metrics, traces and logs go
    ├── scripts/         tools for whoever runs Janus
    └── docs/            guides for them
```

The workflows are in `.github`, because GitHub looks for them only there.

## Read on

| You want to                             | Read                                                                                |
|-----------------------------------------|-------------------------------------------------------------------------------------|
| Use the API, or change it               | [The API](api/README.md)                                                            |
| Connect an application                  | [A new application without users of its own](api/docs/FIRST_APPLICATION.md)         |
| Run Janus                               | [Ops](ops/README.md), [Configuration](api/docs/CONFIGURATION.md)                    |
| Know how it is made, and why            | [Architecture](api/docs/ARCHITECTURE.md), [Decisions](api/docs/decisions/README.md) |
| Know how your passwords and tokens fare | [Security](api/docs/SECURITY.md)                                                    |
| Come from the first version             | [Upgrading](api/docs/UPGRADING.md)                                                  |
| Help, or see what comes next            | [Contributing](CONTRIBUTING.md), [Roadmap](api/docs/ROADMAP.md)                     |

Did you find a way to break in? Tell it
[only to the people of the project](https://github.com/Andersoncrs5/janus/security/advisories/new), please.

## License

[MIT](LICENSE)
