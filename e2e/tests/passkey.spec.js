import { expect, PASSWORD, test as base } from '../support/janus.js';

/** A device that keeps passkeys and recognizes its user, as a phone does with a fingerprint. */
const test = base.extend({
  device: async ({ page }, use) => {
    const session = await page.context().newCDPSession(page);
    await session.send('WebAuthn.enable');
    const { authenticatorId } = await session.send('WebAuthn.addVirtualAuthenticator', {
      options: {
        protocol: 'ctap2',
        transport: 'internal',
        hasResidentKey: true,
        hasUserVerification: true,
        isUserVerified: true,
        automaticPresenceSimulation: true,
      },
    });
    await use({
      touch: (enabled) => session.send('WebAuthn.setAutomaticPresenceSimulation', { authenticatorId, enabled }),
    });
  },

  owner: async ({ page, janus, device }, use) => {
    const user = await janus.createUser('Bia Lima');
    await page.goto('/account');
    const options = await janus.call('POST', '/v1/passkey/options', user);
    const credential = await page.evaluate(async (json) => {
      const publicKey = PublicKeyCredential.parseCreationOptionsFromJSON(json);
      return (await navigator.credentials.create({ publicKey })).toJSON();
    }, options);
    await device.touch(false);
    await janus.call('POST', '/v1/passkey', { token: user.token, body: { name: 'Phone', credential } });
    await use(user);
  },
});

test('a passkey logs its owner in with a button, and the browser remembers it', async ({ page, device, owner }) => {
  await page.addInitScript(() => {
    PublicKeyCredential.isConditionalMediationAvailable = async () => false;
  });
  await page.goto('/login');
  await page.getByLabel('Stay logged in').check();
  await device.touch(true);
  await page.getByRole('button', { name: /passkey/i }).click();

  await expect(page.locator('main')).toContainText(owner.email);
  const cookie = (await page.context().cookies()).find(({ name }) => name.endsWith('janus-session'));
  expect(cookie).toMatchObject({ httpOnly: true, sameSite: 'Lax' });
  expect(cookie.expires).toBeGreaterThan(Date.now() / 1000);
});

test('a passkey fills itself in', async ({ page, device, owner }) => {
  await device.touch(true);
  await page.goto('/login');

  await expect(page.locator('main')).toContainText(owner.email);
});

test('a passkey confirms who somebody is', async ({ page, device, owner }) => {
  await page.goto('/login');
  await page.getByLabel('E-mail').fill(owner.email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Log in', exact: true }).click();
  await expect(page).toHaveURL('/account');

  await device.touch(true);
  await page.goto('/login/confirm?continue=/account/applications');

  await expect(page).toHaveURL('/account/applications');
});
