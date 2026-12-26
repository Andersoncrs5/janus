import { readFileSync } from 'node:fs';
import { expect, logIn, test as base } from '../support/janus.js';

const NOTES = 'http://localhost:8085';

/** The application of examples/notes, which has a login and permissions and not a line of code for them. */
const test = base.extend({
  user: async ({ page, janus }, use) => use(await enter(page, janus)),
});

test('somebody without the role reads, and writes as soon as an operator gives it', async ({ page, janus, user }) => {
  await expect(page.locator('main')).toContainText('You may read, but not write');

  await letWrite(janus, user);
  await logInAgain(page, user);
  await page.getByLabel('Another one').fill('<b>milk</b>');
  await page.getByRole('button', { name: 'Write it down' }).click();

  await expect(page.getByRole('listitem')).toHaveText('<b>milk</b>');
});

test('who an operator logs out in Janus is out in the application too', async ({ page, janus, user }) => {
  await janus.call('DELETE', `/v1/session/user/${user.id}`, { token: await janus.masterToken() });

  // Janus tells the application within seconds
  await expect(async () => {
    await page.goto(NOTES);
    expect(new URL(page.url()).origin).toBe(janus.url);
  }).toPass({ timeout: 15_000 });
});

test('another system reads the notes of everybody, until Janus deletes the user', async ({ page, janus, user }) => {
  await letWrite(janus, user);
  await logInAgain(page, user);
  await page.getByLabel('Another one').fill('milk');
  await page.getByRole('button', { name: 'Write it down' }).click();
  await expect(page.getByRole('listitem')).toHaveText('milk');
  const { access_token: token } = await tokenOfBackup(janus);

  expect(await notesOf(user, token)).toMatchObject([{ text: 'milk' }]);
  await janus.call('DELETE', `/v1/user/${user.id}`, { token: await janus.masterToken() });

  await expect.poll(() => notesOf(user, token)).toEqual([]);
});

test('nobody else reads them there', async ({ user }) => {
  expect((await fetch(`${NOTES}/api/notes`)).status).toBe(401);
  const headers = { Authorization: `Bearer ${user.token}` };
  expect((await fetch(`${NOTES}/api/notes`, { headers })).status, 'a token that is for Janus').toBe(401);
});

/** Somebody new, who comes to the application for the first time. */
async function enter(page, janus) {
  const user = await janus.createUser();
  await page.goto(NOTES);
  await logIn(page, user.email);
  await page.getByRole('button', { name: 'Allow', exact: true }).click();
  await expect(page.getByRole('heading')).toHaveText('The notes of Ana Souza');
  return { ...user, id: subjectOf(user.token) };
}

async function logInAgain(page, user) {
  await page.getByRole('link', { name: 'Log out' }).click();
  await expect(page.getByRole('heading')).toHaveText('You are logged out');
  await page.getByRole('link', { name: 'Log in again' }).click();
  await logIn(page, user.email);
  const allow = page.getByRole('button', { name: 'Allow', exact: true });
  await expect(allow.or(page.getByRole('link', { name: 'Log out' }))).toBeVisible();
  if (await allow.isVisible()) {
    await allow.click();
  }
}

async function letWrite(janus, user) {
  const token = await janus.masterToken();
  const answer = await fetch(`${janus.url}/v1/role?slug=note-writer`, { headers: { Authorization: `Bearer ${token}` } });
  const { content: [role] } = await answer.json();
  await janus.call('POST', '/v1/user-role', { token, body: { userId: user.id, roleId: role.id } });
}

async function tokenOfBackup(janus) {
  const [, secret] = readFileSync('../examples/notes/.env', 'utf8').match(/^BACKUP_SECRET=(.*)$/m);
  const answer = await fetch(`${janus.url}/oauth2/token`, {
    method: 'POST',
    headers: { Authorization: `Basic ${btoa(`notes-backup:${secret}`)}` },
    body: new URLSearchParams({ grant_type: 'client_credentials' }),
  });
  return answer.json();
}

async function notesOf(user, token) {
  const answer = await fetch(`${NOTES}/api/notes`, { headers: { Authorization: `Bearer ${token}` } });
  return (await answer.json()).filter(({ owner }) => owner === user.id);
}

function subjectOf(token) {
  return JSON.parse(Buffer.from(token.split('.')[1], 'base64url')).sub;
}
