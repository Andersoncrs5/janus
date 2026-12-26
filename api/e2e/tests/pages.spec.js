import AxeBuilder from '@axe-core/playwright';
import { expect, logIn, newEmail, test } from '../support/janus.js';

async function expectForEverybody(page) {
  const { violations } = await new AxeBuilder({ page }).analyze();
  expect(violations.map(({ id, help, nodes }) => ({ id, help, where: nodes.map(({ html }) => html) }))).toEqual([]);
  const width = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(width, 'what does not fit in the screen').toBeLessThanOrEqual(0);
}

for (const path of ['/login', '/register', '/forgot-password', '/reset-password', '/confirm-email', '/logout']) {
  test(`everybody can use ${path}`, async ({ page }) => {
    await page.goto(path);

    await expectForEverybody(page);
  });
}

test('everybody can use the pages of an account', async ({ page, janus }) => {
  const { email } = await janus.createUser();
  await page.goto('/account');
  await logIn(page, email);
  await expect(page).toHaveURL('/account');

  for (const path of ['/account', '/account/applications', '/account/logins', '/login/account', '/login/confirm', '/logout']) {
    await page.goto(path);
    await expectForEverybody(page);
  }
});

test('a wrong password says so, and keeps the e-mail', async ({ page, complaints }) => {
  const nobody = newEmail();
  await page.goto('/login');
  await logIn(page, nobody);

  await expect(page.getByRole('alert')).toHaveText(/Wrong e-mail or password/);
  await expect(page.getByLabel('E-mail')).toHaveValue(nobody);
  expect(complaints.splice(0)).toEqual([expect.stringContaining('401')]);
});
