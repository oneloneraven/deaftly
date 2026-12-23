import assert from "node:assert/strict";
import { test } from "node:test";
import { needsDevices } from "./device-scope.mjs";

test("app, core, benchmark and build changes need the device tests", () => {
  for (const path of [
    "app/src/main/kotlin/A.kt",
    "core/x.kt",
    "baselineprofile/src/B.kt",
    "build.gradle.kts",
    "gradle/libs.versions.toml",
    ".github/workflows/device-tests.yml",
    ".github/actions/set-up-device-tests/action.yml",
  ]) {
    assert.ok(needsDevices([path]), path);
  }
});

test("docs, website copy and other workflows don't", () => {
  assert.ok(!needsDevices(["docs/versioning.md", ".github/workflows/promote.yml", "README.md"]));
  assert.ok(!needsDevices([]));
});
