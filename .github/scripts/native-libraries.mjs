import { execFileSync } from "node:child_process";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const PINS = "buildSrc/src/main/kotlin/com/oneloneraven/deaftly/nativelibs/NativeLibraries.kt";
const ARCHIVE =
  /https:\/\/github\.com\/([\w.-]+)\/([\w.-]+)\/(?:releases\/download\/([^/"]+)\/|archive\/refs\/tags\/([^/"]+)\.tar\.gz|archive\/([0-9a-f]{40})\.zip)/g;
const VERSION = /^v?\d+(\.\d+)*$/;

export function pinnedLibraries(source) {
  const pins = [...source.matchAll(ARCHIVE)].map(([, owner, name, release, tag, commit]) => ({
    repo: `${owner}/${name}`,
    name,
    tag: release ?? tag ?? null,
    commit: commit ?? null,
  }));
  const archives = source.match(/url\.set\(/g)?.length ?? 0;
  if (pins.length === 0 || pins.length !== archives) {
    throw new Error(`Understood ${pins.length} of the ${archives} downloads in ${PINS}`);
  }
  return pins;
}

export function newestRelease(releases, { tag, pinnedAt }) {
  return (
    releases
      .filter(
        release =>
          release.tag_name !== tag && !release.draft && !release.prerelease && VERSION.test(release.tag_name) && release.published_at > pinnedAt,
      )
      .sort((a, b) => b.published_at.localeCompare(a.published_at))[0] ?? null
  );
}

export function wantedIssues({ library, pinnedAt, releases, advisories }) {
  const pinned = library.tag ?? library.commit.slice(0, 9);
  const update = `Dependabot doesn't cover this library. Its version and checksum are in \`${PINS}\`, and its record is in \`third_party/\`.`;
  const wanted = advisories
    .filter(advisory => advisory.published_at > pinnedAt)
    .map(advisory => ({
      key: advisory.ghsa_id,
      title: `Check ${library.name} against ${advisory.ghsa_id}`,
      body: `${library.name} published [${advisory.ghsa_id}](${advisory.html_url}) after ${pinned}, the version we build. Check whether it affects how we use the library.\n\n${update}`,
    }));
  const release = newestRelease(releases, { tag: library.tag, pinnedAt });
  if (release) {
    wanted.push({
      key: `Update ${library.name} to `,
      title: `Update ${library.name} to ${release.tag_name}`,
      body: `[${library.name} ${release.tag_name}](${release.html_url}) is out. We build ${pinned}.\n\n${update}`,
    });
  }
  return wanted;
}

// A closed issue is a decision, so the same one is never raised again; an open update moves on to the newest release.
export function planIssue(wanted, issues) {
  if (issues.some(issue => issue.title === wanted.title)) return { action: "none" };
  const open = issues.find(issue => issue.state === "open" && issue.title.startsWith(wanted.key));
  return open ? { action: "edit", number: open.number } : { action: "create" };
}

export function watch({ source, api, createIssue, editIssue, log }) {
  const issues = api("repos/{owner}/{repo}/issues?state=all&creator=github-actions[bot]");
  for (const library of pinnedLibraries(source)) {
    const releases = api(`repos/${library.repo}/releases`);
    // Some versions have a tag but no release, so ours is dated by its commit.
    const [pinned] = api(`repos/${library.repo}/commits/${library.tag ?? library.commit}`);
    const pinnedAt = pinned.commit.committer.date;
    const advisories = api(`repos/${library.repo}/security-advisories`);
    for (const wanted of wantedIssues({ library, pinnedAt, releases, advisories })) {
      const { action, number } = planIssue(wanted, issues);
      log(`${wanted.title}: ${action}`);
      if (action === "create") createIssue(wanted);
      if (action === "edit") editIssue(number, wanted);
    }
  }
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const dryRun = process.argv.includes("--dry-run");
  const gh = args => execFileSync("gh", args, { encoding: "utf8", maxBuffer: 64 * 1024 * 1024 });
  const change = args => (dryRun ? console.log(`Would run gh ${args.slice(0, 5).join(" ")}`) : gh(args));
  watch({
    source: readFileSync(PINS, "utf8"),
    api: path => JSON.parse(gh(["api", "--paginate", "--slurp", path])).flat(),
    createIssue: ({ title, body }) => change(["issue", "create", "--title", title, "--body", body]),
    editIssue: (number, { title, body }) => change(["issue", "edit", String(number), "--title", title, "--body", body]),
    log: console.log,
  });
}
