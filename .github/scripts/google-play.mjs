import { createSign } from "node:crypto";
import { openAsBlob } from "node:fs";

const HOST = "https://androidpublisher.googleapis.com";
const PACKAGE = "com.oneloneraven.deaftly";
const APP = `androidpublisher/v3/applications/${PACKAGE}`;
const NOTES_LANGUAGE = "en-GB";
export const NOTES_LIMIT = 500;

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

/** A set of changes to the app on Google Play. Nothing in it takes effect until it's committed. */
export async function openEdit(account, fetchImpl = fetch) {
  const { access_token: token } = await call(fetchImpl, account.token_uri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: serviceAccountAssertion(account) }),
  });
  const request = (method, url, { type = "application/json", body } = {}) =>
    call(fetchImpl, url, { method, headers: { Authorization: `Bearer ${token}`, "Content-Type": type }, body });
  const { id } = await request("POST", `${HOST}/${APP}/edits`, { body: "{}" });
  const edit = `${HOST}/${APP}/edits/${id}`;

  return {
    /** The newest version people on a track can install, which leaves out any that Google is reviewing or has rejected. */
    async latestPublished(track) {
      const { releases = [] } = await request("GET", `${HOST}/${APP}/tracks/${track}/releases`);
      const published = releases.filter(({ releaseLifecycleState }) => releaseLifecycleState === "RELEASE_LIFECYCLE_STATE_PUBLISHED");
      return Math.max(0, ...published.flatMap(({ activeArtifacts = [] }) => activeArtifacts.map(({ versionCode }) => versionCode)));
    },
    async hasBundle(code) {
      const { bundles = [] } = await request("GET", `${edit}/bundles`);
      return bundles.some(({ versionCode }) => versionCode === code);
    },
    async uploadBundle(path) {
      const url = `${HOST}/upload/${APP}/edits/${id}/bundles?uploadType=media`;
      const { versionCode } = await request("POST", url, { type: "application/octet-stream", body: await openAsBlob(path) });
      return versionCode;
    },
    release(track, { name, code, text }) {
      const releases = [{ name, versionCodes: [String(code)], status: "completed", releaseNotes: [{ language: NOTES_LANGUAGE, text }] }];
      return request("PUT", `${edit}/tracks/${track}`, { body: JSON.stringify({ track, releases }) });
    },
    commit() {
      return request("POST", `${edit}:commit`);
    },
    async commitUnlessInReview() {
      try {
        return await request("POST", `${edit}:commit?changesInReviewBehavior=ERROR_IF_IN_REVIEW`);
      } catch (error) {
        if (!error.message.includes("CHANGES_ALREADY_IN_REVIEW")) throw error;
        throw new Error("Google is still reviewing an earlier change, so nothing was sent. Run this again once that review has finished.");
      }
    },
  };
}
