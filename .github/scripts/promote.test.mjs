import assert from "node:assert/strict";
import { generateKeyPairSync, createVerify } from "node:crypto";
import { test } from "node:test";
import { spawnSync } from "node:child_process";
import { mkdtempSync, readFileSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { mergeNotes, planPromotion, playNotes, releaseToProduction, serviceAccountAssertion, versionCode } from "./promote.mjs";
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

test("Play notes use bullets and stop at Play's limit", () => {
  assert.equal(playNotes("- A\n- B"), "• A\n• B");
  assert.throws(() => playNotes(`- ${"x".repeat(499)}`), /Play allows 500/);
});

test("the version code matches the app's build", () => {
  assert.equal(versionCode("v1.24.3"), 1_024_003);
  assert.equal(versionCode("v0.0.0"), 1);
});

const { privateKey, publicKey } = generateKeyPairSync("rsa", { modulusLength: 2048 });
const account = {
  client_email: "uploader@example.iam.gserviceaccount.com",
  token_uri: "https://oauth2.example/token",
  private_key: privateKey.export({ type: "pkcs8", format: "pem" }),
};

test("the service account assertion is a signed JWT for the publisher scope", () => {
  const [header, claims, signature] = serviceAccountAssertion(account, 1000).split(".");
  const payload = JSON.parse(Buffer.from(claims, "base64url"));

  assert.deepEqual(payload, {
    iss: account.client_email,
    scope: "https://www.googleapis.com/auth/androidpublisher",
    aud: account.token_uri,
    iat: 1000,
    exp: 1600,
  });
  assert.ok(createVerify("RSA-SHA256").update(`${header}.${claims}`).verify(publicKey, signature, "base64url"));
});

test("releasing to production edits the production track and commits", async () => {
  const calls = [];
  const fetchImpl = async (url, init) => {
    calls.push({ url, method: init.method, body: init.body });
    const reply = url === account.token_uri ? { access_token: "t" } : url.endsWith("/edits") ? { id: "e1" } : {};
    return { ok: true, status: 200, text: async () => JSON.stringify(reply) };
  };

  await releaseToProduction({ account, code: 1_025_000, text: "• A", fetchImpl });

  const edits = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/com.oneloneraven.deaftly/edits";
  assert.deepEqual(
    calls.map(({ url, method }) => `${method} ${url}`),
    [`POST ${account.token_uri}`, `POST ${edits}`, `PUT ${edits}/e1/tracks/production`, `POST ${edits}/e1:commit`],
  );
  assert.deepEqual(JSON.parse(calls[2].body).releases, [
    { versionCodes: ["1025000"], status: "completed", releaseNotes: [{ language: "en-GB", text: "• A" }] },
  ]);
});

test("a Play error stops before committing", async () => {
  const fetchImpl = async url => ({
    ok: !url.includes("/tracks/"),
    status: url.includes("/tracks/") ? 403 : 200,
    text: async () => JSON.stringify(url === account.token_uri ? { access_token: "t" } : { id: "e1" }),
  });

  await assert.rejects(releaseToProduction({ account, code: 1, text: "• A", fetchImpl }), /tracks\/production returned 403/);
});

function runPlan(playEnabled) {
  const dir = mkdtempSync(join(tmpdir(), "promote-"));
  const change = "x".repeat(600);
  const release = { tag_name: "v1.0.0", draft: false, prerelease: true, body: `- ${change}`, assets: [{ name: "deaftly.apk" }] };
  const [releases, notes] = [join(dir, "releases.json"), join(dir, "notes.md")];
  writeFileSync(releases, JSON.stringify([release]));
  const script = fileURLToPath(new URL("./promote.mjs", import.meta.url));
  const env = { ...process.env, NOTES_FILE: notes, PLAY_PRODUCTION_ENABLED: playEnabled };
  const run = spawnSync(process.execPath, [script, "plan", "v1.0.0", releases], { env, encoding: "utf8" });
  return { run, notes, change };
}

test("notes too long for Play are published in full when Play is skipped", () => {
  const { run, notes, change } = runPlan("");
  assert.equal(run.status, 0, run.stderr);
  assert.equal(readFileSync(notes, "utf8"), `- ${change}\n`);
});

test("notes too long for Play stop the run when it releases to Play", () => {
  const { run } = runPlan("true");
  assert.equal(run.status, 1);
  assert.match(run.stderr, /Play allows 500/);
});
