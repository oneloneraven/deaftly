import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";
import { checkReleasePaths, matches } from "./check-release-paths.mjs";

const shipped = JSON.parse(readFileSync(new URL("../release-paths.json", import.meta.url), "utf8"));

test("an entry matches a folder, a file type at the top level, or one exact file", () => {
  assert.ok(matches("docs/a/b.md", "docs/"));
  assert.ok(!matches("mydocs/a.md", "docs/"));
  assert.ok(matches("README.md", "*.md"));
  assert.ok(!matches("help/show.md", "*.md"));
  assert.ok(matches(".gitignore", ".gitignore"));
  assert.ok(!matches("app/.gitignore", ".gitignore"));
});

test("only the files that can reach users are reported", () => {
  const { ok, offending } = checkReleasePaths(["docs/a.md", "app/src/main/A.kt", "help/show.md"], shipped);
  assert.equal(ok, false);
  assert.deepEqual(offending, ["app/src/main/A.kt", "help/show.md"]);
});

test("a forbidden path is reported even inside an allowed folder", () => {
  const rules = { noneAllowed: ["docs/"], noneForbidden: ["docs/public.md"] };
  assert.deepEqual(checkReleasePaths(["docs/a.md", "docs/public.md"], rules).offending, ["docs/public.md"]);
});

test("changes to docs, tests and CI pass", () => {
  assert.ok(checkReleasePaths(["docs/a.md", "app/src/test/A.kt", ".github/workflows/test.yml", "README.md"], shipped).ok);
});
