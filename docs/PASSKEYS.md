# Passkeys

A passkey is a pair of keys that takes the place of the password. One key stays in the devices of the user, or in their
password manager, and signs what Janus sends. Janus keeps the other one, which only tells whether the signature is right.
Nobody can guess it, a copy of the database is not enough to log in, and a fake site gets nothing, because the browser only
offers a passkey to the domain it was made for.

The login page of Janus already asks for them. This guide shows how a page of your own adds passkeys and logs in with
them.

## Before you start

| Setting          | What it is                                                                                                           |
|------------------|----------------------------------------------------------------------------------------------------------------------|
| `PASSKEY_DOMAIN` | The domain of the passkeys, such as `example.com`. It is the host of `JANUS_ISSUER` when it is not set                 |
| `FRONT_URL`      | The addresses of the pages that call Janus, separated by commas. Each one must be in that domain or in a subdomain    |

- Choose the domain once. **All the passkeys stop working if it changes**, and nobody can convert them.
- Browsers only allow passkeys over HTTPS. `http://localhost` is the exception, for development.
- An Android application also needs its own address (`android:apk-key-hash:…`) in `JANUS_SECURITY_PASSKEY_ORIGINS`, together
  with the ones of the pages, and Android and iOS ask the domain for a file that names the application
  (`/.well-known/assetlinks.json` and `/.well-known/apple-app-site-association`).

## In the page

The browser reads the options of Janus and writes the answer for it, so the page only carries them from one to the other:

```js
const JANUS = 'http://localhost:8080';

async function call(method, path, { token, body } = {}) {
  const response = await fetch(JANUS + path, {
    method,
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': crypto.randomUUID(),
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    body: JSON.stringify(body),
  });
  const answer = await response.json();
  if (!response.ok) {
    throw Object.assign(new Error(answer.detail), { code: answer.code });
  }
  return answer.data;
}

// A page can only ask for one passkey at a time, so the last question takes the place of the one before it.
// With autofill, the browser waits until the user picks a passkey in the e-mail field.
let question;

function ask(options, autofill = false) {
  question?.abort();
  question = new AbortController();
  return navigator.credentials.get({
    publicKey: PublicKeyCredential.parseRequestOptionsFromJSON(options),
    mediation: autofill ? 'conditional' : 'optional',
    signal: AbortSignal.any([question.signal, AbortSignal.timeout(options.timeout)]),
  });
}

// Needs a login of the last 10 minutes
async function addPasskey(token, name) {
  const options = await call('POST', '/v1/passkey/options', { token });
  const credential = await navigator.credentials.create({
    publicKey: PublicKeyCredential.parseCreationOptionsFromJSON(options),
  });
  return call('POST', '/v1/passkey', { token, body: { name, credential } });
}

async function logIn(autofill = false) {
  const options = await call('POST', '/v1/auth/passkey/options');
  const credential = await ask(options, autofill);
  try {
    return await call('POST', '/v1/auth/passkey', { body: credential });
  } catch (error) {
    if (error.code === 'unknown_passkey') {
      // The user removed it here, so the device should stop offering it
      await PublicKeyCredential.signalUnknownCredential?.({ rpId: options.rpId, credentialId: credential.id });
    }
    throw error;
  }
}

// Confirms who the user is, when an endpoint answers insufficient_user_authentication
async function confirmIdentity(token) {
  const options = await call('POST', '/v1/auth/step-up/passkey/options', { token });
  return call('POST', '/v1/auth/step-up/passkey', { token, body: await ask(options) });
}
```

`logIn()` gives the same answer as a login with a password: the tokens, the user and the roles.

Browsers from before 2025 may not have the two `parse…FromJSON` functions. The library `@simplewebauthn/browser` does the
same, and takes and gives the same JSON.

### Offer the passkeys where people already look

With `autocomplete="username webauthn"`, the browser lists the passkeys next to the e-mails that it knows, and people who
never heard the word log in with them:

```html
<input type="email" name="email" autocomplete="username webauthn" autofocus>
```

```js
async function offerPasskeys(showApplication) {
  while (await PublicKeyCredential.isConditionalMediationAvailable?.()) {
    try {
      return showApplication(await logIn(true));
    } catch (error) {
      if (error.name !== 'TimeoutError') {
        return; // The user did something else
      }
      // The options are only good for 5 minutes, and the page may be open for longer: ask for new ones
    }
  }
}
```

Keep a button that calls `logIn()` too, for who has the passkey in another device.

### Keep the devices up to date

After somebody renames or removes a passkey, tell the browser which ones are left:

```js
const { relyingPartyId, userHandle, passkeys } = await call('GET', '/v1/passkey', { token });

await PublicKeyCredential.signalAllAcceptedCredentials?.({
  rpId: relyingPartyId,
  userId: userHandle,
  allAcceptedCredentialIds: passkeys.map(passkey => passkey.credentialId),
});
```

## When something goes wrong

| Code                | Where                 | What the page does                                                                       |
|---------------------|-----------------------|------------------------------------------------------------------------------------------|
| `invalid_challenge` | All of them           | More than 5 minutes went by, or the answer was already used. Start again                 |
| `invalid_passkey`   | All of them           | The answer cannot be trusted. The log of Janus says why                                  |
| `unknown_passkey`   | Login and step-up     | The passkey was removed, or is of another user                                           |
| `passkey_exists`    | Adding                | It was already added                                                                     |
| `too_many_passkeys` | Adding                | The user has 20 and has to remove one                                                    |

The browser has errors of its own: `NotAllowedError` when the user gives up or takes too long, and `InvalidStateError` when
the device already has a passkey of the user.

## What was decided, and why

- **The device always recognizes the user**, with a fingerprint, the face or a PIN (`userVerification: "required"`). A
  passkey is something that the user has, and this adds something that they are or know. So a login with one has two factors:
  it does not ask for the code of the authenticator app, and the roles of `MFA_REQUIRED_ROLES` work.
- **Nobody types an e-mail.** Every passkey knows which user it is of (`residentKey: "required"`), so the login cannot be
  used to find out who has an account.
- **Any authenticator is good** (`attestation: "none"`). To ask for one brand would leave out most of the devices that people
  have.
- **Each challenge works once**, for 5 minutes, and only for the user and for what it was made.
- **A key that counts its uses must not go back.** That would mean that somebody copied it, so it is refused. The passkeys
  that sync between devices do not count.
- **The password stays**, for the devices without a passkey. A new password does not remove the passkeys, and ends the
  sessions as always.
