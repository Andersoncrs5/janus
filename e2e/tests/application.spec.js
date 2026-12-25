import { Shop } from '../support/shop.js';
import { expect, logIn, newEmail, PASSWORD, test as base } from '../support/janus.js';

const test = base.extend({
  shop: async ({ janus }, use) => {
    const shop = await Shop.open(janus);
    await use(shop);
    shop.close();
  },

  /** Somebody who is logged in to Janus, and allowed the shop to know about them. */
  customer: async ({ page, janus, shop }, use) => {
    const user = await janus.createUser();
    await shop.sendToLogin(page);
    await logIn(page, user.email);
    await page.getByRole('button', { name: 'Allow', exact: true }).click();
    await use({ ...user, tokens: await shop.receive(page) });
  },
});

test('somebody new creates an account on the way, and decides what the application knows', async ({ page, shop }) => {
  const email = newEmail();
  await shop.sendToLogin(page, { prompt: 'create' });
  await page.getByLabel('Name').fill('Ana Souza');
  await page.getByLabel('E-mail').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Create my account' }).click();
  await expect(page.locator('main')).toContainText('Coffee Shop');
  await page.getByRole('button', { name: 'Allow', exact: true }).click();

  const tokens = await shop.receive(page);

  expect(tokens.claims()).toMatchObject({ name: 'Ana Souza', email, email_verified: false, amr: ['pwd'] });
  expect(await shop.userInfo(tokens)).toMatchObject({ sub: tokens.claims().sub, email });
});

test('an application hears that the user does not want', async ({ page, janus, shop }) => {
  const { email } = await janus.createUser();
  await shop.sendToLogin(page, { login_hint: email });
  await expect(page.getByLabel('E-mail')).toHaveValue(email);
  await logIn(page, email);
  await page.getByRole('button', { name: 'Do not allow' }).click();

  expect(await shop.refusal(page)).toBe('access_denied');
});

test('a customer who is logged in comes in without seeing a page', async ({ page, shop, customer }) => {
  for (const response_mode of ['query', 'form_post']) {
    await shop.sendToLogin(page, { response_mode });

    expect((await shop.receive(page)).claims().email).toBe(customer.email);
  }
  await shop.sendToLogin(page, { prompt: 'none', id_token_hint: customer.tokens.id_token });
  expect((await shop.receive(page)).claims().sid).toBe(customer.tokens.claims().sid);
});

test('an application may want the password again, or another account', async ({ page, shop, customer }) => {
  await shop.sendToLogin(page, { max_age: '0' });
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Go on' }).click();
  await shop.receive(page, { maxAge: 5 });

  await shop.sendToLogin(page, { prompt: 'select_account' });
  await expect(page.locator('main')).toContainText(customer.email);
  await page.getByRole('link', { name: /another account/i }).click();
  await expect(page.getByLabel('E-mail')).toBeEditable();
});

test('an application goes on without the user, until it gives its tokens up', async ({ shop, customer }) => {
  const next = await shop.refresh(customer.tokens);
  expect(next.claims().sub).toBe(customer.tokens.claims().sub);
  expect(await shop.knows(next)).toBe(true);

  await shop.revoke(next);

  expect(await shop.knows(next)).toBe(false);
  await expect(shop.refresh(next)).rejects.toMatchObject({ error: 'invalid_grant' });
});

test('a customer takes the access away, and the application hears about it', async ({ page, shop, customer }) => {
  await page.goto('/account');
  await page.getByRole('link', { name: 'Applications that use your account' }).click();
  await expect(page.locator('main')).toContainText('Coffee Shop');
  await page.getByRole('button', { name: 'Remove Coffee Shop' }).click();
  await expect(page.locator('main')).toContainText('No application uses your account');

  await expect(shop.refresh(customer.tokens)).rejects.toMatchObject({ error: 'invalid_grant' });
  expect(await shop.hearLogout()).toMatchObject({ sub: customer.tokens.claims().sub });
});

test('an application logs its user out, and gets them back', async ({ page, shop, customer }) => {
  await page.goto(shop.logoutUrl({ id_token_hint: customer.tokens.id_token, state: 'xyz' }));
  await expect(page).toHaveURL(`${shop.address}/bye?state=xyz`);

  const { sid, events } = await shop.hearLogout();
  expect(sid).toBe(customer.tokens.claims().sid);
  expect(events).toEqual({ 'http://schemas.openid.net/event/backchannel-logout': {} });
  await shop.sendToLogin(page, { prompt: 'none' });
  expect(await shop.refusal(page)).toBe('login_required');
});

test('nobody is logged out without wanting it', async ({ page, shop, customer }) => {
  await page.goto(shop.logoutUrl());
  await expect(page.locator('main')).toContainText(customer.email);
  await page.getByRole('link', { name: 'Stay logged in' }).click();
  await expect(page).toHaveURL(`${shop.address}/bye`);

  await page.goto('/account');
  await expect(page.locator('main')).toContainText(customer.email);
});
