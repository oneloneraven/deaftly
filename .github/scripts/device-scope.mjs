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
  ".github/scripts/check-profile.mjs",
];

export const PROFILE_PATHS = [
  "baselineprofile/",
  "app/src/release/generated/baselineProfiles/",
  ".github/workflows/device-tests.yml",
  ".github/scripts/check-profile.mjs",
];

const PROFILE_LABELS = ["release: minor", "release: major"];

export function needsProfile(changed, labels) {
  return PROFILE_LABELS.some(label => labels.includes(label)) || changed.some(path => PROFILE_PATHS.some(entry => matches(path, entry)));
}

export function needsDevices(changed) {
  return changed.some(path => DEVICE_PATHS.some(entry => matches(path, entry)));
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const changed = readFileSync(0, "utf8").split("\n").filter(Boolean);
  const run = needsDevices(changed);
  console.log(run ? "App or build files changed, so the device tests run." : "Nothing the device tests cover changed, so they're skipped.");
  console.log(`run=${run}`);
  console.log(`profile=${run && needsProfile(changed, JSON.parse(process.env.PR_LABELS))}`);
}
