## What changes, and why

<!-- What somebody who uses Janus notices. "Closes #12", when there is an issue -->

## How do you know that it works?

<!-- The tests that failed before, and what you tried by hand -->

## Before you ask for a review

- [ ] There is a test that fails without the change
- [ ] `./mvnw verify -Pquality -DskipTests` in `api`, and `ops/cicd/lint.sh`, have nothing to say
- [ ] Each commit does one thing, and works without the next one
- [ ] The guides in `docs` say how it is now
- [ ] What worked before still works, or [UPGRADING](https://github.com/Andersoncrs5/janus/blob/master/api/docs/UPGRADING.md)
  says what to do
