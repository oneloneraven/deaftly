import assert from "node:assert/strict";
import { test } from "node:test";
import { addedLines, onlyShipped, ranges, readCoverage, summary } from "./coverage-summary.mjs";

const line = (number, hits) => `<line nr="${number}" mi="${hits ? 0 : 3}" ci="${hits}" mb="0" cb="0"/>`;
const report = `<report name="tested"><package name="com/oneloneraven/deaftly/ui">
<class name="Chat" sourcefilename="Chat.kt"><method name="send" desc="()V" line="2"/></class>
<sourcefile name="Chat.kt">${line(2, 4)}${line(3, 0)}${line(4, 0)}${line(9, 0)}<counter type="LINE" missed="3" covered="1"/></sourcefile>
</package></report>`;
const files = readCoverage(report);
const chat = "app/src/main/kotlin/com/oneloneraven/deaftly/ui/Chat.kt";

test("reads which lines ran", () => {
  assert.deepEqual(
    [...files.get("com/oneloneraven/deaftly/ui/Chat.kt")],
    [
      [2, true],
      [3, false],
      [4, false],
      [9, false],
    ],
  );
});

test("leaves out code that isn't in the app people get", () => {
  const both = new Map([...files, ["com/oneloneraven/deaftly/developer/Tools.kt", new Map([[1, true]])]]);
  assert.deepEqual([...onlyShipped(both, path => path === chat).keys()], ["com/oneloneraven/deaftly/ui/Chat.kt"]);
});

test("finds the lines a patch adds, across hunks", () => {
  assert.deepEqual(
    addedLines("@@ -1,2 +1,3 @@ class A\n one\n+two\n-old\n three\n@@ -9 +10,2 @@\n+ten\n+eleven\n\\ No newline at end of file"),
    [2, 10, 11],
  );
});

test("joins neighbouring lines", () => {
  assert.equal(ranges([2, 3, 4, 9]), "2-4, 9");
});

test("lists only the changed lines no test runs", () => {
  const text = summary(files, [{ filename: chat, patch: "@@ -1 +1,4 @@\n one\n+two\n+three\n+four" }]);
  assert.match(text, /25\.0% of the app's 4 lines/);
  assert.match(text, /Chat\.kt` \| 3-4 \|/);
});

test("says so when every changed line runs", () => {
  assert.match(summary(files, [{ filename: chat, patch: "@@ -1 +1,2 @@\n one\n+two" }]), /every line this PR adds or changes/);
});

test("gives only the total when none of the app's code changed", () => {
  assert.doesNotMatch(summary(files, [{ filename: "docs/a.md", patch: "@@ -1 +1 @@\n+a" }]), /this PR/);
});

test("says when GitHub leaves out a large change", () => {
  assert.match(summary(files, [{ filename: chat, status: "modified", changes: 9000 }]), /too large a change/);
});

test("has nothing to say about a file that only moved or was deleted", () => {
  const moved = { filename: chat, status: "renamed", changes: 0 };
  const deleted = { filename: chat, status: "removed", changes: 9000 };
  assert.match(summary(files, [moved, deleted]), /every line this PR adds or changes/);
});

test("gives only the total without a PR", () => {
  assert.doesNotMatch(summary(files), /this PR/);
});

test("refuses an empty report", () => {
  assert.throws(() => summary(readCoverage("<report/>"), []), /no lines/);
});
