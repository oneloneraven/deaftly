import { readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { openEdit } from "./google-play.mjs";
import { testerNotes } from "./play-notes.mjs";
import { changesIn, hasApk, parts, versionCode } from "./promote.mjs";
import { GENERIC_NOTE } from "./whats-new.mjs";

const TRACK = "alpha";

/** The changes testers haven't been told about yet, oldest first. */
export function planAlpha(releases, tag, latestCode) {
  if (!parts(tag)) throw new Error(`${tag} isn't a vX.Y.Z tag`);
  const code = versionCode(tag);
  const versioned = releases
    .filter(release => !release.draft && parts(release.tag_name))
    .sort((a, b) => versionCode(a.tag_name) - versionCode(b.tag_name));
  const target = versioned.find(release => release.tag_name === tag);
  if (!target || !hasApk(target)) throw new Error(`${tag} hasn't been approved, so it can't go to testers`);
  if (code <= latestCode) throw new Error(`Testers already have ${tag} or a newer version`);
  const notesBetween = (after, upTo) =>
    changesIn(
      versioned
        .filter(release => hasApk(release) && versionCode(release.tag_name) > after && versionCode(release.tag_name) <= upTo)
        .map(release => release.body),
    );
  // A release sent to everyone lists every change since the one before, which can include some testers already have.
  const known = new Set(notesBetween(0, latestCode));
  return { tag, code, changes: notesBetween(latestCode, code).filter(change => !known.has(change)) };
}

export async function promoteToAlpha({ account, releases, tag, bundle, fetchImpl }) {
  const edit = await openEdit(account, fetchImpl);
  const { code, changes } = planAlpha(releases, tag, await edit.latestPublished(TRACK));
  if (!(await edit.hasBundle(code))) {
    const uploaded = await edit.uploadBundle(bundle);
    if (uploaded !== code) throw new Error(`The bundle has version code ${uploaded}, but ${tag} should have ${code}`);
  }
  const text = testerNotes(changes) || GENERIC_NOTE;
  await edit.release(TRACK, { name: tag, code, text });
  await edit.commitUnlessInReview();
  return { tag, code, changes, text };
}

async function main([tag, releasesFile, bundle, resultFile]) {
  const { text, ...result } = await promoteToAlpha({
    account: JSON.parse(process.env.PLAY_SERVICE_ACCOUNT_JSON),
    releases: JSON.parse(readFileSync(releasesFile, "utf8")),
    tag,
    bundle,
  });
  writeFileSync(resultFile, JSON.stringify(result, null, 2));
  console.log(`${tag} (version code ${result.code}) was sent to the closed test on Google Play, with these notes:\n${text}`);
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2)).catch(error => {
    console.error(`::error::${error.message}`);
    process.exit(1);
  });
}
