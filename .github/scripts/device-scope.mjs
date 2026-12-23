import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { matches } from "./check-release-paths.mjs";

export const DEVICE_PATHS = [
  "app/",
  "core/",
  "baselineprofile/",
  "buildSrc/",
  "gradle/",
  "*.gradle.kts",
  "gradle.properties",
  ".github/workflows/device-tests.yml",
  ".github/actions/set-up-device-tests/",
  ".github/scripts/gradle.mjs",
  ".github/scripts/check-startup.mjs",
];

export function needsDevices(changed) {
  return changed.some(path => DEVICE_PATHS.some(entry => matches(path, entry)));
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const changed = readFileSync(0, "utf8").split("\n").filter(Boolean);
  const run = needsDevices(changed);
  console.log(run ? "App or build files changed, so the device tests run." : "Nothing the device tests cover changed, so they're skipped.");
  console.log(`run=${run}`);
}
