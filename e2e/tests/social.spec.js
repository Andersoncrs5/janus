import AxeBuilder from '@axe-core/playwright';
import { expect, logIn, newEmail, test } from '../support/janus.js';
import { Shop } from '../support/shop.js';

const WITH_ACME = { name: 'Continue with Acme' };

test.beforeEach(async ({ janus }) => {
  const providers = await janus.call('GET', '/v1/auth/provider');
  expect(providers.map(({ id }) => id), 'the providers of Janus: docs/TESTING.md says how to add this one')
    .toContain('acme');
});

async function logInAtAcme(page, email, name = 'Ana Souza') {
  await expect(page).toHaveTitle('Acme');
  await page.getByLabel('Work e-mail').fill(email);
  await page.getByLabel('Full name').fill(name);
  await page.getByRole('button', { name: 'Log in at Acme' }).click();
}

test('somebody new gets an account, and gets in again with the same one', async ({ page, context }) => {
  const email = newEmail();
  await page.goto('/register');
  await page.getByRole('link', WITH_ACME).click();
  await logInAtAcme(page, email, 'Bia Lima');

  await expect(page).toHaveURL('/account');
  await expect(page.getByRole('main')).toContainText(email);

  await context.clearCookies();
  await page.goto('/login');
  await page.getByRole('link', WITH_ACME).click();
  await logInAtAcme(page, email, 'Another Name');

  await expect(page).toHaveURL('/account');
  await expect(page.getByRole('main')).toContainText('Bia Lima');
});

test('an application gets its user back from the provider', async ({ page, janus }) => {
  const shop = await Shop.open(janus);
  const email = newEmail();
  await shop.sendToLogin(page);
  await page.getByRole('link', WITH_ACME).click();
  await logInAtAcme(page, email);
  await page.getByRole('button', { name: 'Allow', exact: true }).click();

  const tokens = await shop.receive(page);
  expect(tokens.claims()).toMatchObject({ email, email_verified: true, amr: ['fed'] });
  shop.close();
});

test('who changes their mind there can log in with the password', async ({ page, janus, complaints }) => {
  const { email } = await janus.createUser();
  await page.goto('/login?continue=%2Faccount%2Fapplications');
  await page.getByRole('link', WITH_ACME).click();
  await page.getByRole('button', { name: 'Cancel' }).click();

  await expect(page.getByRole('main')).toContainText('You did not let Acme say who you are');
  expect(complaints.splice(0)).toEqual([expect.stringContaining('401')]);
  await page.getByRole('link', { name: 'Log in' }).click();
  await logIn(page, email);
  await expect(page).toHaveURL('/account/applications');
});

test('an account is not given to who has the same e-mail there, until its user adds the login', async ({
  page, janus, context, complaints,
}) => {
  const { email } = await janus.createUser();
  await page.goto('/login');
  await page.getByRole('link', WITH_ACME).click();
  await logInAtAcme(page, email);
  await expect(page.getByRole('main')).toContainText('There is an account with this e-mail already');
  expect(complaints.splice(0)).toEqual([expect.stringContaining('409')]);

  await page.getByRole('link', { name: 'Log in' }).click();
  await logIn(page, email);
  await page.getByRole('link', { name: 'Logins at other systems' }).click();
  await page.getByRole('button', { name: 'Add Acme' }).click();
  await logInAtAcme(page, email);
  await expect(page).toHaveURL('/account/logins');
  await expect(page.getByRole('heading', { name: 'Acme' })).toBeVisible();
  const { violations } = await new AxeBuilder({ page }).analyze();
  expect(violations).toEqual([]);

  await context.clearCookies();
  await page.goto('/login');
  await page.getByRole('link', WITH_ACME).click();
  await logInAtAcme(page, email);
  await expect(page).toHaveURL('/account');

  await page.getByRole('link', { name: 'Logins at other systems' }).click();
  await page.getByRole('button', { name: 'Remove Acme' }).click();
  await expect(page.getByRole('heading', { name: 'Acme' })).toBeHidden();
});
