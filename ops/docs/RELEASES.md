# Releases

A release is an image that somebody can check: `ghcr.io/andersoncrs5/janus`, for Intel and ARM, signed, with the list of
what is in it and the proof of which commit it comes from.

## What the numbers say

`MAJOR.MINOR.PATCH`, as in [Semantic Versioning](https://semver.org). What counts is what other systems rely on: the
API, the events and commands, the settings, the names of the metrics and the image.

| Number | When                                                                                                              |
|--------|-------------------------------------------------------------------------------------------------------------------|
| Major  | Something that worked does not work any more: a field or an endpoint is gone, a setting has another name, a check |
|        | is stricter, an event has no longer what it had                                                                   |
| Minor  | There is something new, and everything else works as before. Whoever reads JSON has to ignore fields that they do |
|        | not know                                                                                                          |
| Patch  | Something that was wrong is right                                                                                 |

`ops/cicd/api-changes.sh` compares the API with the one of another commit and says what would break.

## Make one

1. Everything is on the main branch, and the check *Good to merge* is green there. So are the last *Slow checks*. When
   they are some days old, start them again.
2. Compare the API with the one of the last release:

   ```bash
   ops/cicd/api-changes.sh v1.0.0
   ```

3. Write what somebody has to do, if there is something, in [the guide for upgrades](../../api/docs/UPGRADING.md).
4. Set the version in `api/pom.xml` and commit it as `chore: release 1.1.0`.
5. Tag that commit and push the tag:

   ```bash
   git tag --annotate v1.1.0 --message "Janus 1.1.0"
   git push origin v1.1.0
   ```

The workflow *Release* does the rest. It stops before it publishes anything when the tag is not the version in
`pom.xml`, or when Trivy finds something serious in the image that has a fix. In the end there are

- the image, as `1.1.0`, `1.1` and `1`. The last two move to the next release, so production uses the first one or, even
  better, the digest,
- a release on GitHub, with what changed, `openapi.yaml` and `asyncapi.yaml`.

From the first release on, nobody changes a migration that is in one: the databases out there ran it already. What
changes in the database is a new file, such as `V2__add_teams.sql`, and the release before has to work with it, because
both run while one replaces the other.

## Check one

The signature is from the workflow itself, not from a key that somebody could lose:

```bash
cosign verify ghcr.io/andersoncrs5/janus:1.1.0 \
  --certificate-oidc-issuer https://token.actions.githubusercontent.com \
  --certificate-identity https://github.com/andersoncrs5/janus/.github/workflows/release.yml@refs/tags/v1.1.0

# The commit, the workflow and the machine that built it
gh attestation verify oci://ghcr.io/andersoncrs5/janus:1.1.0 --repo andersoncrs5/janus

# What is in it, with every version
docker buildx imagetools inspect ghcr.io/andersoncrs5/janus:1.1.0 --format '{{ json .SBOM }}'
```

## Go back

Start the image of the release before. That works as long as the database did not lose what it needs, which is why a
change of the database only takes something away one release after nobody uses it.

When a release must not be used, say so in its description on GitHub and make the next one. Never move a tag: whoever
has the old image would not notice, and whoever checks the signature would not know what to think.
