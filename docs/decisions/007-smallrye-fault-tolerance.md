# ADR-007: SmallRye Fault Tolerance for retries and circuit breakers

- **Status:** Accepted
- **Date:** 2026-12-25
- **Deciders:** The maintainers of Janus

## Context

Everything that Janus asks of others needs a time limit, a retry, a pause when the other one is down, and a limit for
how many wait at once. Resilience4j is what most people know for it in Java.

## Decision

SmallRye Fault Tolerance, with its `Guard` in the code and not with annotations. It has the same patterns: retry,
circuit breaker, bulkhead, timeout, rate limit and fallback.

## Options considered

| Dimension       | SmallRye Fault Tolerance | Resilience4j         | Loops by hand |
|-----------------|--------------------------|----------------------|---------------|
| Complexity      | Low                      | Medium               | Low at first  |
| Virtual threads | Yes                      | Partly               | Yes           |
| Metrics         | In Micrometer, by itself | With one more module | None          |
| Part of Quarkus | Yes                      | No                   | –             |

### SmallRye Fault Tolerance

**For:** Comes with Quarkus, in versions that fit. Works in a native image.

**Against:** Fewer examples on the internet.

### Resilience4j

**For:** Many people know it.

**Against:** A second library for what is already there, with its own threads and settings.

### Loops by hand

**For:** No library.

**Against:** Each one is a bit different, and none of them ever pauses.

## Trade-off analysis

Both do the same. What is already there wins, as long as nobody mixes them.

## Consequences

- Each call to another system goes through one of the guards, and a test fails when one does not.
- Only errors that may go away are tried again. "Your password is wrong" is not one of them.

## Action items

- [x] A test that finds calls without a guard
- [x] Alerts for circuit breakers that stay open
