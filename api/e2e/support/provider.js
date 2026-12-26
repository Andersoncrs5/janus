import { mkdir, readFile, writeFile } from 'node:fs/promises';
import http from 'node:http';
import { randomUUID } from 'node:crypto';
import { calculateJwkThumbprint, exportJWK, generateKeyPair, importJWK, SignJWT } from 'jose';

/**
 * A company whose people log in with its own OpenID provider. It believes whatever they write in its login page.
 */
const PORT = 8099;
const ISSUER = `http://localhost:${PORT}`;
const KEY_FILE = new URL('../node_modules/.cache/provider-key.json', import.meta.url);
const key = await readFile(KEY_FILE, 'utf8').then(JSON.parse).catch(newKey);
const { kty, n, e, kid } = key;
const logins = new Map();

/** The key has to be there the next time too, because Janus remembers it. */
async function newKey() {
  const { privateKey } = await generateKeyPair('RS256', { extractable: true });
  const jwk = await exportJWK(privateKey);
  jwk.kid = await calculateJwkThumbprint(jwk);
  await mkdir(new URL('.', KEY_FILE), { recursive: true });
  await writeFile(KEY_FILE, JSON.stringify(jwk), { mode: 0o600 });
  return jwk;
}

const pages = {
  '/.well-known/openid-configuration': (request, response) => json(response, {
    issuer: ISSUER,
    authorization_endpoint: `${ISSUER}/authorize`,
    token_endpoint: `${ISSUER}/token`,
    jwks_uri: `${ISSUER}/keys`,
  }),

  '/keys': (request, response) => json(response, { keys: [{ kty, n, e, kid }] }),

  '/authorize': (request, response, query) => {
    const hidden = [...query].map(([name, value]) => `<input type="hidden" name="${name}" value="${escape(value)}">`);
    response.writeHead(200, { 'Content-Type': 'text/html' }).end(`<!doctype html><html lang="en"><title>Acme</title>
      <link rel="icon" href="data:,"><h1>Acme</h1><form action="/login">${hidden.join('')}
      <label>Work e-mail <input name="email"></label><label>Full name <input name="name"></label>
      <button>Log in at Acme</button><button formaction="/cancel">Cancel</button></form>`);
  },

  '/login': (request, response, query) => {
    const code = randomUUID();
    logins.set(code, Object.fromEntries(query));
    goBack(response, query, { code });
  },

  '/cancel': (request, response, query) => goBack(response, query, { error: 'access_denied' }),

  '/token': async (request, response) => {
    const login = logins.get(new URLSearchParams(await text(request)).get('code'));
    const idToken = await new SignJWT({ email: login.email, email_verified: true, name: login.name, nonce: login.nonce })
      .setProtectedHeader({ alg: 'RS256', kid })
      .setIssuer(ISSUER).setAudience(login.client_id).setSubject(login.email).setIssuedAt().setExpirationTime('5m')
      .sign(await importJWK(key, 'RS256'));
    json(response, { access_token: 'access', token_type: 'Bearer', id_token: idToken });
  },
};

function goBack(response, query, answer) {
  const address = new URL(query.get('redirect_uri'));
  Object.entries({ ...answer, state: query.get('state') }).forEach((entry) => address.searchParams.set(...entry));
  response.writeHead(302, { Location: address.href }).end();
}

function json(response, content) {
  response.writeHead(200, { 'Content-Type': 'application/json' }).end(JSON.stringify(content));
}

const escape = (value) => value.replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;');

async function text(request) {
  let body = '';
  for await (const part of request) {
    body += part;
  }
  return body;
}

http.createServer((request, response) => {
  const { pathname, searchParams } = new URL(request.url, ISSUER);
  const page = pages[pathname];
  return page ? page(request, response, searchParams) : response.writeHead(pathname === '/' ? 200 : 404).end();
}).listen(PORT);
