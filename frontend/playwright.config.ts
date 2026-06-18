import { defineConfig, devices } from "@playwright/test";
import { existsSync } from "node:fs";
import { fileURLToPath } from "node:url";

const env = Object.fromEntries(
  Object.entries(process.env).filter((entry): entry is [string, string] => entry[1] !== undefined),
);

const storageRoot = fileURLToPath(new URL("./.playwright/orbit-storage", import.meta.url));
const configuredBrowserChannel = process.env.PLAYWRIGHT_BROWSER_CHANNEL;
const browserChannel =
  configuredBrowserChannel === "bundled"
    ? undefined
    : configuredBrowserChannel ?? (hasSystemChrome() ? "chrome" : undefined);

export default defineConfig({
  testDir: "./e2e",
  timeout: 30_000,
  expect: {
    timeout: 10_000,
  },
  fullyParallel: false,
  forbidOnly: Boolean(process.env.CI),
  retries: process.env.CI ? 1 : 0,
  workers: 1,
  reporter: [["list"]],
  use: {
    baseURL: "http://127.0.0.1:1420",
    screenshot: "only-on-failure",
    trace: "retain-on-failure",
  },
  projects: [
    {
      name: browserChannel ?? "chromium",
      use: {
        ...devices["Desktop Chrome"],
        ...(browserChannel ? { channel: browserChannel } : {}),
      },
    },
  ],
  webServer: [
    {
      command: "cd ../backend && ./mvnw spring-boot:run",
      url: "http://localhost:8080/actuator/health",
      timeout: 120_000,
      reuseExistingServer: !process.env.CI,
      env: {
        ...env,
        ORBIT_STORAGE_ROOT: storageRoot,
        ORBIT_REQUEST_TIMEOUT: "5s",
      },
    },
    {
      command: "pnpm dev",
      url: "http://127.0.0.1:1420",
      timeout: 60_000,
      reuseExistingServer: !process.env.CI,
      env: {
        ...env,
        VITE_ORBIT_API_BASE_URL: "http://localhost:8080",
      },
    },
  ],
});

function hasSystemChrome() {
  return [
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    "/usr/bin/google-chrome",
    "/usr/bin/google-chrome-stable",
    "/opt/google/chrome/chrome",
    process.env.LOCALAPPDATA
      ? `${process.env.LOCALAPPDATA}\\Google\\Chrome\\Application\\chrome.exe`
      : "",
    process.env.PROGRAMFILES
      ? `${process.env.PROGRAMFILES}\\Google\\Chrome\\Application\\chrome.exe`
      : "",
    process.env["ProgramFiles(x86)"]
      ? `${process.env["ProgramFiles(x86)"]}\\Google\\Chrome\\Application\\chrome.exe`
      : "",
  ].some((candidate) => candidate && existsSync(candidate));
}
