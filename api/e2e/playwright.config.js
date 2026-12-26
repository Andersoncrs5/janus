import { defineConfig, devices } from '@playwright/test';

export default defineConfig({
  testDir: 'tests',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  timeout: 30_000,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  webServer: [
    { command: 'node support/provider.js', url: 'http://localhost:8099', reuseExistingServer: true },
    { command: '../examples/notes/run.sh', url: 'http://localhost:8085/bye', reuseExistingServer: true, timeout: 180_000 },
  ],
  use: {
    baseURL: process.env.JANUS_URL ?? 'http://localhost:8080',
    trace: process.env.CI ? 'retain-on-failure' : 'off',
  },
  projects: [
    { name: 'computer', use: { ...devices['Desktop Chrome'], colorScheme: 'light' } },
    { name: 'phone', use: { ...devices['Pixel 7'], colorScheme: 'dark' } },
  ],
});
