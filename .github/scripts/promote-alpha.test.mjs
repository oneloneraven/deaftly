import assert from "node:assert/strict";
import { mkdtempSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { test } from "node:test";
import { account, fakePlay, onTrack } from "./fake-google-play.mjs";
import { planAlpha, promoteToAlpha } from "./promote-alpha.mjs";
import { GENERIC_NOTE } from "./whats-new.mjs";

const release = (tag, body, { prerelease = true, approved = true } = {}) => ({
  tag_name: tag,
  draft: false,
  prerelease,
  assets: approved ? [{ name: `deaftly-${tag.slice(1)}.apk` }] : [],
  body,
});

const releases = [
  release("v1.34.3", "- Third"),
  release("v1.34.2", "- Rejected", { approved: false }),
  release("v1.34.1", `- ${GENERIC_NOTE}`),
  release("v1.34.0", "- First\r\n- Second"),
  release("v1.33.10", "- Old"),
];

const COMMIT = "POST :commit?changesInReviewBehavior=ERROR_IF_IN_REVIEW";
const UPLOAD = "POST /bundles?uploadType=media";

function bundle() {
  const path = join(mkdtempSync(join(tmpdir(), "alpha-")), "app.aab");
  writeFileSync(path, "bundle");
  return path;
}

test("testers hear about every approved release since the last one they had", () => {
  assert.deepEqual(planAlpha(releases, "v1.34.3", 1_033_010), {
    tag: "v1.34.3",
    code: 1_034_003,
    changes: ["First", "Second", "Third"],
  });
  assert.deepEqual(planAlpha(releases, "v1.34.0", 1_033_010).changes, ["First", "Second"]);
});

test("a release that went to everyone doesn't repeat what testers already have", () => {
  const released = [release("v1.34.0", "- Old\n- First", { prerelease: false }), release("v1.33.10", "- Old")];
  assert.deepEqual(planAlpha(released, "v1.34.0", 1_033_010).changes, ["First"]);
});

test("releases that can't go to testers are refused", () => {
  assert.throws(() => planAlpha(releases, "v1.34.2", 0), /hasn't been approved/);
  assert.throws(() => planAlpha(releases, "v9.0.0", 0), /hasn't been approved/);
  assert.throws(() => planAlpha(releases, "latest", 0), /isn't a vX.Y.Z tag/);
  assert.throws(() => planAlpha(releases, "v1.34.0", 1_034_000), /already have v1.34.0 or a newer version/);
});

test("promoting uploads the bundle, sets the notes and commits without cancelling a review", async () => {
  const play = fakePlay({ published: [onTrack(1_033_010)], uploaded: 1_034_003 });

  const result = await promoteToAlpha({ account, releases, tag: "v1.34.3", bundle: bundle(), fetchImpl: play.fetchImpl });

  assert.deepEqual(play.names(), ["POST token", "POST edits", "GET tracks/alpha/releases", "GET /bundles", UPLOAD, "PUT /tracks/alpha", COMMIT]);
  assert.deepEqual(play.sent("PUT /tracks/alpha"), {
    track: "alpha",
    releases: [
      {
        name: "v1.34.3",
        versionCodes: ["1034003"],
        status: "completed",
        releaseNotes: [{ language: "en-GB", text: "• Third\n• Second\n• First" }],
      },
    ],
  });
  assert.deepEqual(result.changes, ["First", "Second", "Third"]);
});

test("a bundle Google Play already has isn't uploaded again", async () => {
  const play = fakePlay({ published: [onTrack(1_033_010)], bundles: [1_034_003] });
  await promoteToAlpha({ account, releases, tag: "v1.34.3", bundle: "missing.aab", fetchImpl: play.fetchImpl });
  assert.ok(!play.names().includes(UPLOAD));
  assert.ok(play.names().includes(COMMIT));
});

test("a bundle for another version stops the run before anything changes", async () => {
  const play = fakePlay({ uploaded: 1_034_000 });
  await assert.rejects(promoteToAlpha({ account, releases, tag: "v1.34.3", bundle: bundle(), fetchImpl: play.fetchImpl }), /should have 1034003/);
  assert.ok(!play.names().includes(COMMIT));
});

test("a release with nothing testers would notice still gets a note", async () => {
  const play = fakePlay({ published: [onTrack(1_034_000)], bundles: [1_034_001] });
  const result = await promoteToAlpha({ account, releases, tag: "v1.34.1", fetchImpl: play.fetchImpl });
  assert.equal(result.text, GENERIC_NOTE);
  assert.deepEqual(result.changes, []);
});

test("a review already under way is left alone, with a clear message", async () => {
  const play = fakePlay({ bundles: [1_034_003], failing: { [COMMIT]: '{"reason":"CHANGES_ALREADY_IN_REVIEW"}' } });
  await assert.rejects(promoteToAlpha({ account, releases, tag: "v1.34.3", fetchImpl: play.fetchImpl }), /still reviewing an earlier change/);
});

test("a build Google rejected can be sent again, and its changes aren't lost", async () => {
  const published = [onTrack(1_033_010), onTrack(1_034_003, "NOT_APPROVED")];
  const play = fakePlay({ published, bundles: [1_034_003] });
  const result = await promoteToAlpha({ account, releases, tag: "v1.34.3", fetchImpl: play.fetchImpl });
  assert.deepEqual(result.changes, ["First", "Second", "Third"]);
});
