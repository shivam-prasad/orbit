import { copyFileSync, existsSync, mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { spawnSync } from "node:child_process";

const scriptDir = dirname(fileURLToPath(import.meta.url));
const frontendRoot = resolve(scriptDir, "..");
const repositoryRoot = resolve(frontendRoot, "..");
const backendRoot = resolve(repositoryRoot, "backend");
const mavenWrapper = process.platform === "win32" ? "mvnw.cmd" : "./mvnw";

const packageResult = spawnSync(mavenWrapper, ["-DskipTests", "package"], {
  cwd: backendRoot,
  stdio: "inherit",
  shell: process.platform === "win32",
});

if (packageResult.status !== 0) {
  process.exit(packageResult.status ?? 1);
}

const sourceJar = resolve(backendRoot, "target", "orbit-backend.jar");
if (!existsSync(sourceJar)) {
  throw new Error(`Expected backend JAR was not found: ${sourceJar}`);
}

const stagedJar = resolve(frontendRoot, "src-tauri", "resources", "backend", "orbit-backend.jar");
mkdirSync(dirname(stagedJar), { recursive: true });
copyFileSync(sourceJar, stagedJar);
console.log(`Staged backend sidecar JAR at ${stagedJar}`);
