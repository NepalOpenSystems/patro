import { defineConfig } from "@playwright/test";

const port = 4318;

export default defineConfig({
  testDir: "e2e",
  fullyParallel: true,
  // One test looks at every page in turn.
  timeout: 60_000,
  forbidOnly: !!process.env.CI,
  reporter: "list",
  use: { baseURL: `http://localhost:${port}`, channel: "chrome", timezoneId: "Australia/Sydney" },
  webServer: {
    command: `npm run build && npx vite preview --port ${port} --strictPort`,
    port,
    reuseExistingServer: !process.env.CI,
  },
});
