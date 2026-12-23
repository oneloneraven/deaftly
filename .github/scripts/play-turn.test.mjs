import assert from "node:assert/strict";
import { test } from "node:test";
import { turn, uploadStarted, waitForTurn } from "./play-turn.mjs";

const run = (head_branch, status, steps = []) => ({ head_branch, status, steps });
const upload = (status, conclusion = null) => ({ name: "Upload the bundle to Google Play internal and closed testing", status, conclusion });
const jobsOf = async ({ steps }) => [{ steps }];
const decide = (tag, runs) => turn(tag, runs, jobsOf);

test("a release on its own uploads straight away", async () => {
  assert.deepEqual(await decide("v1.2.3", [run("v1.2.3", "in_progress")]), { action: "upload" });
});

test("releases approved together go lowest version first", async () => {
  const runs = [run("v1.10.0", "in_progress"), run("v1.9.0", "queued"), run("v1.9.1", "in_progress")];

  assert.deepEqual(await decide("v1.9.0", runs), { action: "upload" });
  assert.deepEqual(await decide("v1.9.1", runs), { action: "wait", because: "v1.9.0" });
  assert.equal((await decide("v1.10.0", runs)).action, "wait");
});

test("releases that are finished, failed, rejected or not approved don't hold up the rest", async () => {
  const runs = [run("v1.0.0", "completed"), run("v1.0.1", "waiting")];

  assert.deepEqual(await decide("v1.0.2", runs), { action: "upload" });
});

test("a release is skipped once a newer one is uploading or uploaded", async () => {
  for (const step of [upload("in_progress"), upload("completed", "success")]) {
    assert.deepEqual(await decide("v1.0.0", [run("v1.0.1", "in_progress", [step])]), { action: "skip", because: "v1.0.1" });
  }
});

test("a newer release that failed or skipped its upload doesn't stop an older one", async () => {
  for (const step of [upload("completed", "failure"), upload("completed", "skipped"), upload("pending")]) {
    assert.deepEqual(await decide("v1.0.0", [run("v1.0.1", "completed", [step])]), { action: "upload" });
  }
});

test("a job that hasn't started has no steps", () => {
  assert.equal(uploadStarted([{ status: "queued" }]), false);
});

test("waiting ends when the older release finishes, even if a check fails on the way", async () => {
  const answers = [
    async () => [run("v1.0.0", "in_progress")],
    async () => {
      throw new Error("GitHub answered 502");
    },
    async () => [run("v1.0.0", "completed")],
  ];
  const lines = [];
  const options = { listRuns: () => answers.shift()(), jobsOf, wait: async () => {}, log: line => lines.push(line) };

  assert.equal(await waitForTurn("v1.0.1", options), true);
  assert.equal(answers.length, 0);
  assert.match(lines[1], /502/);
});

test("a skipped release says which newer one went first", async () => {
  const lines = [];
  const listRuns = async () => [run("v1.0.1", "completed", [upload("completed", "success")])];

  assert.equal(await waitForTurn("v1.0.0", { listRuns, jobsOf, wait: async () => {}, log: line => lines.push(line) }), false);
  assert.match(lines[0], /^::warning::v1\.0\.1 /);
});

test("a release gives up rather than waiting for ever", async () => {
  const listRuns = async () => [run("v1.0.0", "in_progress")];

  await assert.rejects(waitForTurn("v1.0.1", { listRuns, jobsOf, wait: async () => {}, log: () => {} }), /Run this job again/);
});
