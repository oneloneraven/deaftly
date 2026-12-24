import assert from "node:assert/strict";
import { test } from "node:test";
import { NOTES_LIMIT } from "./google-play.mjs";
import { playNotes, testerNotes, WHATS_NEW_LINK } from "./play-notes.mjs";

test("notes that fit are sent in full, with bullets", () => {
  assert.equal(playNotes("- A\n- B\n"), "• A\n• B");
  assert.equal([...playNotes(`- ${"x".repeat(NOTES_LIMIT - 2)}`)].length, NOTES_LIMIT);
});

test("notes over Play's limit become a link to the website", () => {
  assert.equal(playNotes(`- ${"x".repeat(NOTES_LIMIT - 1)}`), WHATS_NEW_LINK);
});

test("testers' notes are newest first and leave out what doesn't fit", () => {
  assert.equal(testerNotes(["A", "B"]), "• B\n• A");
  const long = "x".repeat(300);
  assert.equal(testerNotes([`old ${long}`, "small", `new ${long}`]), `• new ${long}\n• small`);
  assert.equal(testerNotes([]), "");
});
