import { randomUUID } from 'node:crypto';
import { test as base, expect } from '@playwright/test';

export const PASSWORD = 'correct horse battery staple';

const MASTER = {
  email: process.env.JANUS_MASTER_EMAIL ?? 'admin@janus.local',
  password: process.env.JANUS_MASTER_PASSWORD ?? 'MasterPassword123!',
};

// Too many logins with one account at the same time look like somebody who guesses its password
let master;

/** The API of Janus, as programs use it. */
export class Janus {
  constructor(url) {
    this.url = url;
  }

  async call(method, path, { token, body } = {}) {
    const answer = await fetch(this.url + path, {
      method,
      headers: {
        'Content-Type': 'application/json',
        'Idempotency-Key': randomUUID(),
        ...(token && { Authorization: `Bearer ${token}` }),
      },
      body: body && JSON.stringify(body),
    });
    const { data, detail } = await answer.json();
    if (!answer.ok) {
      throw new Error(`${method} ${path} answered ${answer.status}: ${detail}`);
    }
    return data;
  }

  async masterToken() {
    master ??= this.call('POST', '/v1/auth/login', { body: MASTER });
    return (await master).token;
  }

  /** Somebody new, who is not logged in to the browser. */
  async createUser(fullName = 'Ana Souza') {
    const email = newEmail();
    const { token } = await this.call('POST', '/v1/auth/register', { body: { email, fullName, password: PASSWORD } });
    return { email, fullName, token };
  }
}

export function newEmail() {
  return `ana.${randomUUID().slice(0, 13)}@example.org`;
}

export async function logIn(page, email) {
  await page.getByLabel('E-mail').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Log in', exact: true }).click();
}

/** Every test fails when the browser has something to complain about, such as something that the page may not do. */
export const test = base.extend({
  janus: async ({ baseURL }, use) => use(new Janus(baseURL)),

  complaints: [async ({ page }, use) => {
    const complaints = [];
    page.on('console', (message) => {
      if (['error', 'warning'].includes(message.type())) {
        complaints.push(message.text());
      }
    });
    page.on('pageerror', (error) => complaints.push(String(error)));
    await use(complaints);
    expect(complaints, 'what the browser complains about').toEqual([]);
  }, { auto: true }],
});

export { expect };
