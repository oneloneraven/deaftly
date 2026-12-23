import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { test } from "node:test";
import { fileURLToPath } from "node:url";

const script = fileURLToPath(new URL("./check-help.mjs", import.meta.url));
const page = (title, order, body = "") => `---\ntitle: ${title}\norder: ${order}\n---\n${body}`;

function check(files) {
  const dir = mkdtempSync(join(tmpdir(), "help-"));
  try {
    for (const [name, text] of Object.entries(files)) writeFileSync(join(dir, name), text);
    const { status, stdout, stderr } = spawnSync(process.execPath, [script, dir], { encoding: "utf8" });
    return { status, stdout, stderr };
  } finally {
    rmSync(dir, { recursive: true });
  }
}

test("complete pages that link to each other pass", () => {
  const result = check({ "a.md": page("A", 1, "[B](b.md#part) and [site](https://deaftly.com)"), "b.md": page("B", 2) });
  assert.equal(result.status, 0, result.stderr);
  assert.match(result.stdout, /2 help pages checked/);
});

test("each kind of mistake fails and names the page", () => {
  const cases = [
    [{ "a.md": "No front matter" }, /a\.md has no front matter/],
    [{ "a.md": "---\norder: 1\n---\n" }, /a\.md is missing title/],
    [{ "a.md": "---\ntitle: A\n---\n" }, /a\.md is missing order/],
    [{ "a.md": page("A", 1), "b.md": page("B", 1) }, /b\.md has the same order as a\.md/],
    [{ "a.md": page("A", 1, "[Gone](gone.md)") }, /a\.md links to missing page gone\.md/],
  ];
  for (const [files, message] of cases) {
    const result = check(files);
    assert.equal(result.status, 1);
    assert.match(result.stderr, message);
  }
});
