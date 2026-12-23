import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { mkdtempSync, readFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { test } from "node:test";
import { fileURLToPath } from "node:url";
import { PLAY_NOTES_LIMIT, PLAY_NOTES_LINK, playNotes } from "./play-notes.mjs";

test("notes that fit are sent in full, with bullets", () => {
  assert.equal(playNotes("- A\r\n- B\n"), "• A\n• B");
  const longest = `- ${"x".repeat(PLAY_NOTES_LIMIT - 2)}`;
  assert.equal([...playNotes(longest)].length, PLAY_NOTES_LIMIT);
});

test("notes over Play's limit become a link to the website", () => {
  assert.equal(playNotes(`- ${"x".repeat(PLAY_NOTES_LIMIT - 1)}`), PLAY_NOTES_LINK);
});

test("a test build's notes are written where the upload looks for them", () => {
  const folder = join(mkdtempSync(join(tmpdir(), "play-notes-")), "whatsnew");
  const script = fileURLToPath(new URL("./play-notes.mjs", import.meta.url));

  const run = spawnSync(process.execPath, [script, folder], { env: { ...process.env, RELEASE_NOTES: "- A\n- B" }, encoding: "utf8" });

  assert.equal(run.status, 0, run.stderr);
  assert.equal(readFileSync(join(folder, "whatsnew-en-GB"), "utf8"), "• A\n• B");
});
