import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";
import { newestRelease, pinnedLibraries, planIssue, wantedIssues, watch } from "./native-libraries.mjs";

const library = { repo: "Tencent/ncnn", name: "ncnn", tag: "20261020", commit: null };
const release = (tag_name, published_at, extra = {}) => ({ tag_name, published_at, html_url: `https://example.test/${tag_name}`, ...extra });
const advisory = (ghsa_id, published_at) => ({ ghsa_id, published_at, html_url: `https://example.test/${ghsa_id}` });
const pinnedAt = "2026-10-20T00:00:00Z";

test("every native library in the build is found, with its version or commit", () => {
  const source = readFileSync(
    new URL("../../buildSrc/src/main/kotlin/com/oneloneraven/deaftly/nativelibs/NativeLibraries.kt", import.meta.url),
    "utf8",
  );
  const pins = pinnedLibraries(source);
  assert.deepEqual(
    pins.map(pin => pin.name),
    ["ncnn", "sherpa-ncnn", "kaldi-native-fbank", "kissfft"],
  );
  assert.ok(pins.every(pin => Boolean(pin.tag) !== Boolean(pin.commit)));
});

test("a download it can't read stops the run instead of going unwatched", () => {
  const known = 'url.set("https://github.com/a/b/archive/refs/tags/v1.0.0.tar.gz")';
  assert.equal(pinnedLibraries(known).length, 1);
  assert.throws(() => pinnedLibraries(`${known}\nurl.set("https://example.test/c.zip")`), /1 of the 2/);
  assert.throws(() => pinnedLibraries(""), /0 of the 0/);
});

test("the newest release is the latest numbered one after ours", () => {
  const releases = [
    release("asr-models", "2026-12-20T00:00:00Z"),
    release("v3.0.0", "2026-12-19T00:00:00Z", { prerelease: true }),
    release("v2.1.0", "2026-11-01T00:00:00Z"),
    release("v2.2.0", "2026-12-01T00:00:00Z"),
    release("v2.0.0", pinnedAt),
  ];
  assert.equal(newestRelease(releases, { tag: "v2.0.0", pinnedAt: "2026-10-19T00:00:00Z" }).tag_name, "v2.2.0");
  assert.equal(newestRelease(releases, { tag: "v2.2.0", pinnedAt: "2026-11-30T00:00:00Z" }), null);
});

test("advisories published after our version are raised, older ones are not", () => {
  const advisories = [advisory("GHSA-old", "2026-05-28T00:00:00Z"), advisory("GHSA-new", "2026-12-01T00:00:00Z")];
  const wanted = wantedIssues({ library, pinnedAt, releases: [], advisories });
  assert.deepEqual(
    wanted.map(issue => issue.title),
    ["Check ncnn against GHSA-new"],
  );
});

test("an issue is raised once, and an open update moves on to the newest release", () => {
  const wanted = { key: "Update ncnn to ", title: "Update ncnn to 20270101", body: "" };
  assert.deepEqual(planIssue(wanted, []), { action: "create" });
  assert.deepEqual(planIssue(wanted, [{ number: 1, state: "closed", title: wanted.title }]), { action: "none" });
  assert.deepEqual(planIssue(wanted, [{ number: 1, state: "closed", title: "Update ncnn to 20261201" }]), { action: "create" });
  assert.deepEqual(planIssue(wanted, [{ number: 1, state: "open", title: "Update ncnn to 20261201" }]), { action: "edit", number: 1 });
});

test("a run raises what is new, dating our version by its commit", () => {
  const source = 'url.set("https://github.com/Tencent/ncnn/releases/download/20261020/ncnn.zip")';
  const created = [];
  const answers = {
    "repos/{owner}/{repo}/issues?state=all&creator=github-actions[bot]": [],
    "repos/Tencent/ncnn/releases": [release("20270101", "2027-01-01T00:00:00Z"), release("20261020", "2026-10-20T03:40:10Z")],
    "repos/Tencent/ncnn/commits/20261020": [{ commit: { committer: { date: pinnedAt } } }],
    "repos/Tencent/ncnn/security-advisories": [],
  };
  watch({ source, api: path => answers[path], createIssue: issue => created.push(issue.title), editIssue: () => {}, log: () => {} });
  assert.deepEqual(created, ["Update ncnn to 20270101"]);
});
