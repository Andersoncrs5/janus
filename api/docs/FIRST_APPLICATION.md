# A New Application Without Users of Its Own

You start another application, and somebody asks for a login, a forgotten password, a second factor, roles, and a list
of who did what. Leave all of that to Janus. Your application has no table of users, no password and no page to log in,
only this:

- a library for OpenID Connect, which every language has,
- the number of the user (`sub`) in the tables that belong to somebody,
- the names of its own permissions, such as `notes:write`.

[examples/notes](../examples/notes) is such an application. It has six small classes, and none of them knows Janus.

## Try it

With a JDK 25, Python 3 and Docker:

```bash
docker compose --file ops/docker/compose.yaml up --build --wait
api/examples/notes/run.sh
```

1. Open <http://localhost:8085>. You are at Janus, because nobody knows you yet. Create an account.
2. Janus asks whether *Notes* may know your name. Allow it, and you are back in the application. You may read, but not
   write.
3. Give yourself the role, and log in again:

   ```bash
   api/examples/notes/setup.py you@example.com
   ```

4. Write something down. Then delete the account at Janus as an operator, and look at how the notes go with it:
   `DELETE /v1/user/{id}`, or the page at <http://localhost:8080/docs>.

## How it works

### Janus knows the application

[setup.py](../examples/notes/setup.py) sends what an operator would. It says that there is an application `notes`, where
its users come back to, which permissions it has, and which role has them. Run it for every place where the application
runs, such as test and production. It only adds what is missing.

| What                        | Request                                          | In the example                                        |
|-----------------------------|--------------------------------------------------|-------------------------------------------------------|
| What somebody can do        | `POST /v1/permission`                            | `notes:write`, `notes:export`                         |
| Who can do it               | `POST /v1/role`, `POST /v1/role-permission`      | The role *Note writer* has `notes:write`              |
| The application, for people | `POST /v1/oauth-client` for `AUTHORIZATION_CODE` | `notes`, with the addresses where the browser returns |
| Another system              | `POST /v1/oauth-client` for `CLIENT_CREDENTIALS` | `notes-backup`, with `notes:export`                   |
| Which person has which role | `POST /v1/user-role`, or a [group][groups]       | Who you give it                                       |

The secret comes back once. It belongs where the application has its secrets, and never in the repository.

### People log in

The [settings](../examples/notes/src/main/resources/application.properties) say where Janus is. The library does the
rest: it sends the browser away, checks what comes back, keeps the login in a cookie and gets new tokens.

```properties
quarkus.oidc.auth-server-url=${JANUS:http://localhost:8080}
quarkus.oidc.application-type=web-app
quarkus.oidc.client-id=notes
quarkus.oidc.credentials.secret=${NOTES_SECRET}
quarkus.oidc.authentication.scopes=profile,notes:write
quarkus.oidc.authentication.pkce-required=true
```

A new way to log in, such as a passkey or an account at Google, needs no change here. Your users have it when
[Janus](SOCIAL_LOGIN.md) has it.

### Some may do more

The application asks for the scope `notes:write`, and the token has it only when the user has that permission. With
`roles.role-claim-path=scope` it is a role for Quarkus:

```java
@POST
@RolesAllowed("notes:write")
public Response write(@RestForm String text) {
    notes.write(user.getSubject(), text);
```

Who loses the role cannot write after 15 minutes at most, when the application gets the next token. Who gets it can,
after another login. When 15 minutes are too long, [ask Janus](ACCESS.md) at that moment.

### What belongs to whom

`user.getSubject()` is the `sub`. It is all that the application writes down, because it never changes and nobody ever
gets the one of somebody else. An e-mail does change.

### Other systems use the API

They get a token with their own secret, and bring it along. The application checks who signed it, and that it is for
`notes`. A token for something else gets 401, and one without the permission gets 403.

```bash
. api/examples/notes/.env
TOKEN=$(curl -s http://localhost:8080/oauth2/token -u "notes-backup:$BACKUP_SECRET" \
  -d grant_type=client_credentials | jq -r .access_token)
curl http://localhost:8085/api/notes -H "Authorization: Bearer $TOKEN"
```

### Out is out everywhere

- The link `/logout` ends the login in the application **and** in Janus.
- Who logs out somewhere else, changes the password or is turned off by an operator is out here within seconds. Janus
  calls `/logged-out`, and the library checks that it was Janus.

Test the second one with your library, and with two people. Quarkus 3.40 forgets such a call when anybody else logs in
before the user comes back. So the example remembers it in
[EndedLogins](../examples/notes/src/main/java/com/example/notes/EndedLogins.java). Without that, somebody goes on until
the next token, which is 15 minutes at most.

Janus has to reach the application for that, and in a container `localhost` is the container. To try it on your machine,
start Janus with the network of the machine:
`docker compose -f ops/docker/compose.yaml -f ops/docker/compose.e2e.yaml up --build --wait`.

### Hear what happens to users

Janus writes to Kafka [what happens](EVENTS.md). The example listens to one topic, and forgets what belonged to a user
who is gone:

```java
@Incoming("users")
public void hear(String message) {
    JsonObject event = new JsonObject(message);
    if ("org.janus.user.deleted".equals(event.getString("type"))) {
        notes.forget(event.getString("subject"));
    }
}
```

An event may come twice, so what you do with it has to be right the second time too. Without Kafka, leave this out.

### Tests need no Janus

[The tests](../examples/notes/src/test/java/com/example/notes/NotesTest.java) say who is there with `@TestSecurity`, and
send events from memory. So they take seconds, and everybody can run them.

## Your own application

- [ ] Think of names for what one can do: the application, a colon and what it is, as in `orders:cancel`. Do not ask for
      roles in the code. Roles are for the people who give them, and they change.
- [ ] Register it. `isTrusted` is for applications of the house: nobody has to allow what they know.
- [ ] Ask for no more scopes than you need. People see them.
- [ ] Use the library of your language, with PKCE. [Which type](OAUTH.md#which-one-to-use) depends on where it runs.
- [ ] Write down `sub`, and nothing else about the user. Ask for the name when you show it.
- [ ] Check `aud` in your API ([all of the checks](OAUTH.md#check-a-token-in-an-api)).
- [ ] Give Janus an address for the logout, and listen to `org.janus.user.deleted`.
- [ ] Set `JANUS_ISSUER` to the address that both the browser and your server use. It is in every token, and the library
      refuses another one.

You do not want to change an application? Then [the gateway asks](ACCESS.md#let-the-gateway-ask) for it.

[groups]: ACCESS.md#groups
