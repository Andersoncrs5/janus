// Lets people use a passkey, with a button and in the e-mail field, where the browser lists the ones that it has.
// The page works without this: the button is only there in a browser that knows what a passkey is.
(() => {
  const form = document.querySelector('form');
  const button = document.getElementById('passkey');
  const problem = document.getElementById('problem');
  let question;

  // The browser wants bytes, and Janus writes them in base64url
  const toBytes = text =>
    Uint8Array.from(atob(text.replace(/-/g, '+').replace(/_/g, '/')), character => character.charCodeAt(0));
  const toText = bytes =>
    btoa(String.fromCharCode(...new Uint8Array(bytes))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');

  // What Janus says about a passkey is for the user to read. What the browser says is not
  class Refusal extends Error {
    constructor({ code, detail }) {
      super(detail);
      this.code = code;
    }
  }

  async function post(path, body) {
    const response = await fetch(path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    });
    const answer = response.status === 204 ? {} : await response.json();
    if (!response.ok) {
      throw new Refusal(answer);
    }
    return answer.data;
  }

  // The browser takes one question at a time, so the last one takes the place of the one before it
  async function ask(options, mediation) {
    question?.abort();
    question = new AbortController();
    const { signal } = question;
    const late = setTimeout(controller => controller.abort(new DOMException('Too late', 'TimeoutError')),
      options.timeout, question);
    try {
      return await navigator.credentials.get({
        mediation,
        signal,
        publicKey: {
          ...options,
          challenge: toBytes(options.challenge),
          allowCredentials: options.allowCredentials.map(passkey => ({ ...passkey, id: toBytes(passkey.id) })),
        },
      });
    } finally {
      clearTimeout(late);
    }
  }

  async function logIn(options, mediation) {
    const { id, response } = await ask(options, mediation);
    try {
      await post(`${button.dataset.login}?stay=${Boolean(form.elements.stay?.checked)}`, {
        id,
        response: {
          clientDataJSON: toText(response.clientDataJSON),
          authenticatorData: toText(response.authenticatorData),
          signature: toText(response.signature),
          userHandle: response.userHandle && toText(response.userHandle),
        },
      });
    } catch (error) {
      if (error.code === 'unknown_passkey') {
        // The user removed it here, so the device should stop offering it
        PublicKeyCredential.signalUnknownCredential?.({ rpId: options.rpId, credentialId: id }).catch(() => {});
      }
      throw error;
    }
    location.replace(form.elements.continue.value);
  }

  // Nobody asked for the passkeys in the e-mail field, and the button is still there
  const noOffer = () => {};

  function explain(error) {
    problem.textContent =
      error instanceof Refusal ? error.message : 'The passkey did not work. Try again, or use your password';
    problem.hidden = false;
  }

  // The question is only good for some minutes, and the page may be open for longer
  async function offer() {
    while (await PublicKeyCredential.isConditionalMediationAvailable?.()) {
      const options = await post(button.dataset.options);
      try {
        return await logIn(options, 'conditional');
      } catch (error) {
        if (error instanceof Refusal) {
          explain(error);
        } else if (error.name !== 'TimeoutError') {
          return;
        }
      }
    }
  }

  if (button && window.PublicKeyCredential) {
    button.hidden = false;
    button.addEventListener('click', async () => {
      button.disabled = true;
      try {
        await logIn(await post(button.dataset.options), 'optional');
      } catch (error) {
        explain(error);
        offer().catch(noOffer);
      }
      button.disabled = false;
    });
    offer().catch(noOffer);
  }
})();
