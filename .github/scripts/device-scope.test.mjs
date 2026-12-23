import assert from "node:assert/strict";
import { test } from "node:test";
import { needsDevices, needsProfile } from "./device-scope.mjs";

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

test("minor and major releases check the start-up profile, and patches don't", () => {
  const changed = ["app/src/main/kotlin/A.kt"];
  assert.ok(needsProfile(changed, ["release: minor"]));
  assert.ok(needsProfile(changed, ["bug", "release: major"]));
  assert.ok(!needsProfile(changed, ["release: patch"]));
  assert.ok(!needsProfile(changed, []));
});

test("a change to the profile or its journeys checks it, whatever the label", () => {
  assert.ok(needsProfile(["baselineprofile/src/B.kt"], ["release: patch"]));
  assert.ok(needsProfile(["app/src/release/generated/baselineProfiles/baseline-prof.txt"], ["release: patch"]));
});
