import { createSign } from "node:crypto";
import { readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { GENERIC_NOTE } from "./whats-new.mjs";

const VERSION = /^v(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/;
const PLAY = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications";
export const PACKAGE = "com.oneloneraven.deaftly";
export const PLAY_NOTES_LIMIT = 500;
export const PLAY_NOTES_LANGUAGE = "en-GB";

function parts(tag) {
  const match = VERSION.exec(tag);
  return match?.slice(1).map(Number);
}

export function compareVersions(a, b) {
  const [x, y] = [parts(a), parts(b)];
  return x[0] - y[0] || x[1] - y[1] || x[2] - y[2];
}

export function versionCode(tag) {
  const [major, minor, patch] = parts(tag);
  return Math.max(major * 1_000_000 + minor * 1_000 + patch, 1);
}

const hasApk = release => release.assets.some(asset => asset.name.endsWith(".apk"));

export function planPromotion(releases, tag) {
  if (!parts(tag)) throw new Error(`${tag} isn't a vX.Y.Z tag`);
  const versioned = releases.filter(release => !release.draft && parts(release.tag_name));
  const target = versioned.find(release => release.tag_name === tag);
  if (!target) throw new Error(`${tag} has no published GitHub Release`);
  if (!target.prerelease) throw new Error(`${tag} is already released to everyone`);
  if (!hasApk(target)) throw new Error(`${tag} has no APK, so it was never approved for beta`);
  const production = versioned
    .filter(release => !release.prerelease)
    .map(release => release.tag_name)
    .sort(compareVersions)
    .at(-1);
  if (production && compareVersions(tag, production) <= 0) {
    throw new Error(`${tag} isn't newer than ${production}, which everyone already has`);
  }
  const betas = versioned
    .filter(release => release.prerelease && hasApk(release))
    .filter(release => compareVersions(release.tag_name, tag) <= 0)
    .filter(release => !production || compareVersions(release.tag_name, production) > 0)
    .sort((a, b) => compareVersions(a.tag_name, b.tag_name));
  return { tag, production, betas: betas.map(release => release.tag_name), notes: mergeNotes(betas.map(release => release.body)) };
}

export function mergeNotes(bodies) {
  const lines = [];
  for (const body of bodies) {
    for (const line of (body ?? "").replace(/\r\n/g, "\n").split("\n")) {
      const change = line.trim().replace(/^[-*]\s+/, "");
      if (change && change !== GENERIC_NOTE && !lines.includes(change)) lines.push(change);
    }
  }
  return (lines.length ? lines : [GENERIC_NOTE]).map(change => `- ${change}`).join("\n");
}

export function playNotes(notes) {
  const text = notes.replace(/^- /gm, "• ");
  if ([...text].length > PLAY_NOTES_LIMIT) {
    throw new Error(
      `The merged notes are ${[...text].length} characters; Play allows ${PLAY_NOTES_LIMIT}. Shorten them on the GitHub Release and run this again.`,
    );
  }
  return text;
}

const base64url = value => Buffer.from(value).toString("base64url");

export function serviceAccountAssertion(account, now = Math.floor(Date.now() / 1000)) {
  const header = base64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = base64url(
    JSON.stringify({
      iss: account.client_email,
      scope: "https://www.googleapis.com/auth/androidpublisher",
      aud: account.token_uri,
      iat: now,
      exp: now + 600,
    }),
  );
  const signature = createSign("RSA-SHA256").update(`${header}.${claims}`).sign(account.private_key, "base64url");
  return `${header}.${claims}.${signature}`;
}

async function call(fetchImpl, url, init) {
  const response = await fetchImpl(url, init);
  const text = await response.text();
  if (!response.ok) throw new Error(`${init.method} ${url.replace(/\?.*/, "")} returned ${response.status}: ${text}`);
  return text ? JSON.parse(text) : {};
}

export async function releaseToProduction({ account, code, text, fetchImpl = fetch }) {
  const { access_token: token } = await call(fetchImpl, account.token_uri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: serviceAccountAssertion(account) }),
  });
  const headers = { Authorization: `Bearer ${token}`, "Content-Type": "application/json" };
  const edits = `${PLAY}/${PACKAGE}/edits`;
  const { id } = await call(fetchImpl, edits, { method: "POST", headers, body: "{}" });
  await call(fetchImpl, `${edits}/${id}/tracks/production`, {
    method: "PUT",
    headers,
    body: JSON.stringify({
      track: "production",
      releases: [{ versionCodes: [String(code)], status: "completed", releaseNotes: [{ language: PLAY_NOTES_LANGUAGE, text }] }],
    }),
  });
  await call(fetchImpl, `${edits}/${id}:commit`, { method: "POST", headers });
}

async function main([command, tag, releasesFile]) {
  if (command === "plan") {
    const releases = JSON.parse(readFileSync(releasesFile, "utf8"));
    const plan = planPromotion(releases, tag);
    if (process.env.PLAY_PRODUCTION_ENABLED === "true") playNotes(plan.notes);
    writeFileSync(process.env.NOTES_FILE, `${plan.notes}\n`);
    console.log(`Promoting ${plan.tag} over ${plan.production ?? "no earlier release"}, with notes from ${plan.betas.join(", ")}`);
    return;
  }
  if (command === "play") {
    const account = JSON.parse(process.env.PLAY_SERVICE_ACCOUNT_JSON);
    const text = playNotes(readFileSync(process.env.NOTES_FILE, "utf8").trim());
    await releaseToProduction({ account, code: versionCode(tag), text });
    console.log(`${tag} (version code ${versionCode(tag)}) is released to production on Google Play`);
    return;
  }
  throw new Error("Usage: promote.mjs plan vX.Y.Z <releases.json> | play vX.Y.Z");
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2)).catch(error => {
    console.error(`::error::${error.message}`);
    process.exit(1);
  });
}
