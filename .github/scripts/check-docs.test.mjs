import assert from "node:assert/strict";
import { test } from "node:test";
import { docProblems } from "./check-docs.mjs";

const sources = { "app/src/test/ChatTest.kt": "class ChatTest {\n    fun sends() {}\n}" };
const repository = {
  files: Object.keys(sources),
  exists: path => ["docs/workflow.md", "app/build.gradle.kts", ...Object.keys(sources)].includes(path),
  read: path => sources[path],
};
const check = text => docProblems("docs/page.md", text, repository);

test("names that exist pass", () => {
  const text = "[Workflow](workflow.md#git), [site](https://deaftly.com), [here](#part), `app/build.gradle.kts`, `ChatTest`, `ChatTest.sends`";
  assert.deepEqual(check(text), []);
});

test("each missing name is reported", () => {
  assert.match(check("[Old](old.md)")[0], /links to old\.md/);
  assert.match(check("`app/old.kts`")[0], /names app\/old\.kts/);
  assert.match(check("`OldTest`")[0], /names the test OldTest/);
  assert.match(check("`ChatTest.old`")[0], /names ChatTest\.old/);
});

test("commands and code blocks are left alone", () => {
  assert.deepEqual(check("`connectedAndroidTest`\n```\napp/old.kts [x](old.md)\n```\n"), []);
});
