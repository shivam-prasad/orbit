import { expect, test } from "@playwright/test";

test("loads the app, edits a GET request, and displays the real backend response", async ({ page }) => {
  await page.goto("/");

  await expect(page.getByRole("heading", { name: "Orbit" })).toBeVisible();
  await expect(page.getByText("Awaiting response")).toBeVisible();

  await page.getByTitle("New request").click();
  await page.getByLabel("Request name").fill("Health Smoke");
  await page.getByLabel("HTTP method").selectOption("GET");
  await page.getByLabel("Request URL").fill("http://localhost:8080/actuator/health");
  const requestEditor = page.locator(".editor-surface");
  await requestEditor.getByPlaceholder("name").fill("source");
  await requestEditor.getByPlaceholder("value").fill("e2e");

  await page.getByRole("button", { name: "Send" }).click();

  const responsePanel = page.locator(".response-panel");
  await expect(responsePanel.locator(".response-metrics")).toContainText("200");
  await expect(responsePanel.locator(".response-body")).toContainText('"status": "UP"');

  await responsePanel.getByRole("button", { name: "Headers" }).click();
  await expect(responsePanel).toContainText("content-type");
  await expect(page.locator(".history-panel")).toContainText("Health Smoke");
});

test("displays a meaningful API error from the real backend", async ({ page }) => {
  await page.goto("/");

  await page.getByLabel("Request URL").fill("{{missingBaseUrl}}/health");
  await page.getByRole("button", { name: "Send" }).click();

  await expect(page.locator(".response-panel")).toContainText("Missing environment variable(s): missingBaseUrl");
});
