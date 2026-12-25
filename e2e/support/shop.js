import http from 'node:http';
import { createRemoteJWKSet, jwtVerify } from 'jose';
import * as oidc from 'openid-client';

const SCOPES = 'openid profile email offline_access';

/** An application with a server, which logs its users in with a library that knows nothing about Janus. */
export class Shop {
  #server;
  #arrivals = [];
  #logouts = [];
  #waiting = [];

  static async open(janus, settings = {}) {
    const shop = new Shop();
    shop.janus = janus;
    shop.address = await shop.#listen();
    shop.registration = await janus.call('POST', '/v1/oauth-client', {
      token: await janus.masterToken(),
      body: {
        name: 'Coffee Shop',
        type: 'CONFIDENTIAL',
        grantTypes: ['AUTHORIZATION_CODE', 'REFRESH_TOKEN'],
        scopes: SCOPES.split(' '),
        redirectUris: [`${shop.address}/callback`],
        postLogoutRedirectUris: [`${shop.address}/bye`],
        backchannelLogoutUri: `${shop.address}/logged-out`,
        ...settings,
      },
    });
    shop.config = await oidc.discovery(new URL(janus.url), shop.registration.clientId, shop.registration.clientSecret,
      undefined, { execute: [oidc.allowInsecureRequests] });
    return shop;
  }

  async #listen() {
    this.#server = http.createServer(async (request, response) => {
      const body = await text(request);
      const url = new URL(request.url, this.address);
      if (url.pathname === '/logged-out') {
        this.#logouts.push(new URLSearchParams(body).get('logout_token'));
        this.#wake();
        response.writeHead(200).end();
        return;
      }
      if (url.pathname === '/callback') {
        this.#arrivals.push(request.method === 'POST' ? formOf(url, body) : url);
        this.#wake();
      }
      response.writeHead(200, { 'Content-Type': 'text/html' })
        .end(`<!doctype html><title>Coffee Shop</title><link rel="icon" href="data:,"><h1>${url.pathname}</h1>`);
    });
    await new Promise((resolve) => this.#server.listen(0, '127.0.0.1', resolve));
    return `http://localhost:${this.#server.address().port}`;
  }

  #wake() {
    this.#waiting.splice(0).forEach((wake) => wake());
  }

  async #next(queue) {
    while (queue.length === 0) {
      await new Promise((resolve) => this.#waiting.push(resolve));
    }
    return queue.shift();
  }

  /** Sends the user to Janus. */
  async sendToLogin(page, parameters = {}) {
    const verifier = oidc.randomPKCECodeVerifier();
    this.checks = {
      pkceCodeVerifier: verifier,
      expectedState: oidc.randomState(),
      expectedNonce: oidc.randomNonce(),
      idTokenExpected: true,
    };
    await page.goto(oidc.buildAuthorizationUrl(this.config, {
      redirect_uri: `${this.address}/callback`,
      scope: SCOPES,
      state: this.checks.expectedState,
      nonce: this.checks.expectedNonce,
      code_challenge: await oidc.calculatePKCECodeChallenge(verifier),
      code_challenge_method: 'S256',
      ...parameters,
    }).href);
  }

  /** Waits for the user to come back, and changes the code for tokens. The library checks everything. */
  async receive(page, checks = {}) {
    const arrival = await this.#next(this.#arrivals);
    await page.waitForURL(`${this.address}/callback**`);
    return oidc.authorizationCodeGrant(this.config, arrival, { ...this.checks, ...checks });
  }

  async refusal(page) {
    return this.receive(page).then(() => 'none', (problem) => problem.error);
  }

  userInfo(tokens) {
    return oidc.fetchUserInfo(this.config, tokens.access_token, tokens.claims().sub);
  }

  refresh(tokens) {
    return oidc.refreshTokenGrant(this.config, tokens.refresh_token);
  }

  revoke(tokens) {
    return oidc.tokenRevocation(this.config, tokens.refresh_token);
  }

  async knows(tokens) {
    return (await oidc.tokenIntrospection(this.config, tokens.access_token)).active;
  }

  logoutUrl(parameters) {
    return oidc.buildEndSessionUrl(this.config, {
      post_logout_redirect_uri: `${this.address}/bye`, ...parameters,
    }).href;
  }

  /** Waits until Janus says that a login is over. */
  async hearLogout() {
    const token = await this.#next(this.#logouts);
    const keys = createRemoteJWKSet(new URL(this.config.serverMetadata().jwks_uri));
    const { payload } = await jwtVerify(token, keys, {
      issuer: this.config.serverMetadata().issuer,
      audience: this.registration.clientId,
      typ: 'logout+jwt',
      maxTokenAge: 120,
    });
    return payload;
  }

  close() {
    this.#server.close();
  }
}

async function text(request) {
  let all = '';
  for await (const part of request) {
    all += part;
  }
  return all;
}

function formOf(url, body) {
  return new Request(url, {
    method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body,
  });
}
