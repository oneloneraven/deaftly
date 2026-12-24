import assert from "node:assert/strict";
import { createVerify } from "node:crypto";
import { test } from "node:test";
import { account, fakePlay, publicKey } from "./fake-google-play.mjs";
import { openEdit, serviceAccountAssertion } from "./google-play.mjs";

test("the service account assertion is a signed JWT for the publisher scope", () => {
  const [header, claims, signature] = serviceAccountAssertion(account, 1000).split(".");

  assert.deepEqual(JSON.parse(Buffer.from(claims, "base64url")), {
    iss: account.client_email,
    scope: "https://www.googleapis.com/auth/androidpublisher",
    aud: account.token_uri,
    iat: 1000,
    exp: 1600,
  });
  assert.ok(createVerify("RSA-SHA256").update(`${header}.${claims}`).verify(publicKey, signature, "base64url"));
});

test("the latest version on a track leaves out drafts, which testers don't have", async () => {
  const track = {
    releases: [
      { status: "draft", versionCodes: ["1035000"] },
      { status: "completed", versionCodes: ["1033010"] },
    ],
  };
  assert.equal(await (await openEdit(account, fakePlay({ track }).fetchImpl)).latestOn("alpha"), 1_033_010);
  assert.equal(await (await openEdit(account, fakePlay().fetchImpl)).latestOn("alpha"), 0);
});

test("an error from Google Play names the request that failed", async () => {
  const play = fakePlay({ failing: { "PUT /tracks/alpha": "no permission" } });
  const edit = await openEdit(account, play.fetchImpl);
  await assert.rejects(edit.release("alpha", { name: "v1.0.0", code: 1_000_000, text: "• A" }), /tracks\/alpha returned 400: no permission/);
});
