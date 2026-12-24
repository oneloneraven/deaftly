import assert from "node:assert/strict";
import { test } from "node:test";
import { spawnSync } from "node:child_process";
import { mkdtempSync, readFileSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { account, fakePlay } from "./fake-google-play.mjs";
import { mergeNotes, planPromotion, releaseToProduction, versionCode } from "./promote.mjs";
import { GENERIC_NOTE } from "./whats-new.mjs";

const apk = tag => [{ name: `deaftly-${tag.slice(1)}.apk` }];
const release = (tag, { prerelease = true, assets = apk(tag), body = `- Change in ${tag}` } = {}) => ({
  tag_name: tag,
  draft: false,
  prerelease,
  assets,
  body,
});

const history = [
  release("v1.24.0", { prerelease: false }),
  release("v1.24.1"),
  release("v1.24.2", { assets: [] }),
  release("v1.24.3", { body: `- ${GENERIC_NOTE}` }),
  release("v1.25.0"),
];

test("promotion gathers the approved betas since the last release to everyone", () => {
  const plan = planPromotion(history, "v1.25.0");

  assert.equal(plan.production, "v1.24.0");
  assert.deepEqual(plan.betas, ["v1.24.1", "v1.24.3", "v1.25.0"]);
  assert.equal(plan.notes, "- Change in v1.24.1\n- Change in v1.25.0");
});

test("promoting an earlier beta leaves later ones for the next promotion", () => {
  assert.deepEqual(planPromotion(history, "v1.24.1").betas, ["v1.24.1"]);
});

test("promotion refuses releases that can't go to everyone", () => {
  assert.throws(() => planPromotion(history, "v1.24.0"), /already released/);
  assert.throws(() => planPromotion(history, "v1.24.2"), /never approved/);
  assert.throws(() => planPromotion(history, "v9.0.0"), /no published GitHub Release/);
  assert.throws(() => planPromotion(history, "latest"), /isn't a vX.Y.Z tag/);
  assert.throws(
    () => planPromotion([release("v1.24.1"), release("v1.24.0", { prerelease: false }), release("v1.25.0", { prerelease: false })], "v1.24.1"),
    /isn't newer than v1.25.0/,
  );
});

test("notes keep each change once and fall back to the generic note", () => {
  assert.equal(mergeNotes(["- A\n- B", "* B\r\n- C"]), "- A\n- B\n- C");
  assert.equal(mergeNotes([`- ${GENERIC_NOTE}`, null]), `- ${GENERIC_NOTE}`);
});

test("the version code matches the app's build", () => {
  assert.equal(versionCode("v1.24.3"), 1_024_003);
  assert.equal(versionCode("v0.0.0"), 1);
});

test("releasing to everyone reuses the build testers had", async () => {
  const play = fakePlay({ bundles: [1_025_000] });

  await releaseToProduction({ account, tag: "v1.25.0", text: "• A", fetchImpl: play.fetchImpl });

  assert.deepEqual(play.names(), ["POST token", "POST edits", "GET /bundles", "PUT /tracks/production", "POST :commit"]);
  assert.deepEqual(play.sent("PUT /tracks/production").releases, [
    { name: "v1.25.0", versionCodes: ["1025000"], status: "completed", releaseNotes: [{ language: "en-GB", text: "• A" }] },
  ]);
});

test("a build Google Play has never had is uploaded first", async () => {
  const bundle = join(mkdtempSync(join(tmpdir(), "promote-")), "deaftly-1.25.0.aab");
  writeFileSync(bundle, "bundle");
  const play = fakePlay({ uploaded: 1_025_000 });

  await releaseToProduction({ account, tag: "v1.25.0", text: "• A", bundle, fetchImpl: play.fetchImpl });

  const upload = play.names().findIndex(name => name.includes("uploadType=media"));
  assert.ok(upload > 0);
  assert.deepEqual(play.names().slice(upload + 1), ["PUT /tracks/production", "POST :commit"]);
});

test("nothing goes to everyone when the build is missing or isn't this version", async () => {
  const bundle = join(mkdtempSync(join(tmpdir(), "promote-")), "deaftly-1.25.0.aab");
  const attempt = play => releaseToProduction({ account, tag: "v1.25.0", text: "• A", bundle, fetchImpl: play.fetchImpl });

  const missing = fakePlay();
  await assert.rejects(attempt(missing), /isn't on Google Play, and the bundle .* wasn't found/);
  writeFileSync(bundle, "bundle");
  const wrong = fakePlay({ uploaded: 1_024_000 });
  await assert.rejects(attempt(wrong), /version code 1024000, but v1.25.0 should have 1025000/);

  for (const play of [missing, wrong]) assert.ok(!play.names().includes("POST :commit"));
});

test("a Play error stops before committing", async () => {
  const play = fakePlay({ bundles: [1_025_000], failing: { "PUT /tracks/production": "no" } });
  await assert.rejects(releaseToProduction({ account, tag: "v1.25.0", text: "• A", fetchImpl: play.fetchImpl }), /tracks\/production returned 400/);
  assert.ok(!play.names().includes("POST :commit"));
});

test("the plan writes the notes in full, however long they are", () => {
  const dir = mkdtempSync(join(tmpdir(), "promote-"));
  const change = "x".repeat(600);
  const [releases, notes] = [join(dir, "releases.json"), join(dir, "notes.md")];
  writeFileSync(releases, JSON.stringify([release("v1.0.0", { body: `- ${change}` })]));
  const script = fileURLToPath(new URL("./promote.mjs", import.meta.url));

  const run = spawnSync(process.execPath, [script, "plan", "v1.0.0", releases], { env: { ...process.env, NOTES_FILE: notes }, encoding: "utf8" });

  assert.equal(run.status, 0, run.stderr);
  assert.equal(readFileSync(notes, "utf8"), `- ${change}\n`);
});
