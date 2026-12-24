import { generateKeyPairSync } from "node:crypto";

export const { privateKey, publicKey } = generateKeyPairSync("rsa", { modulusLength: 2048 });

export const account = {
  client_email: "uploader@example.iam.gserviceaccount.com",
  token_uri: "https://oauth2.example/token",
  private_key: privateKey.export({ type: "pkcs8", format: "pem" }),
};

export const onTrack = (versionCode, state = "PUBLISHED") => ({
  releaseLifecycleState: `RELEASE_LIFECYCLE_STATE_${state}`,
  activeArtifacts: [{ versionCode }],
});

/** Stands in for Google Play and records each request as "METHOD last/part/of/the/path". */
export function fakePlay({ published = [], bundles = [], uploaded, failing = {} } = {}) {
  const calls = [];
  const replies = [
    [/\/token$/, { access_token: "t" }],
    [/\/edits$/, { id: "e1" }],
    [/\/upload\/.*\/bundles\?/, { versionCode: uploaded }],
    [/\/bundles$/, { bundles: bundles.map(versionCode => ({ versionCode })) }],
    [/\/tracks\/\w+\/releases$/, { releases: published }],
  ];
  const fetchImpl = async (url, { method, body }) => {
    const call = `${method} ${url.replace(/^.*\/edits\/e1/, "").replace(/^https.*?\/(?=tracks\/|[^/]+$)/, "")}`;
    calls.push({ call, body });
    const failure = failing[call];
    const reply = replies.find(([pattern]) => pattern.test(url))?.[1] ?? {};
    return { ok: !failure, status: failure ? 400 : 200, text: async () => failure ?? JSON.stringify(reply) };
  };
  return { fetchImpl, names: () => calls.map(({ call }) => call), sent: call => JSON.parse(calls.find(made => made.call === call).body) };
}
