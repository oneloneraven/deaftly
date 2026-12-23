import { appendFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { compareVersions } from "./promote.mjs";

const VERSION = /^v\d{1,3}\.\d{1,3}\.\d{1,3}$/;
const UPLOAD_STEP = /^Upload the bundle to Google Play/;
const APPROVED_AND_RUNNING = ["queued", "in_progress"];
const POLL_SECONDS = 20;
const GIVE_UP_AFTER_SECONDS = 40 * 60;

export function uploadStarted(jobs) {
  return jobs
    .flatMap(job => job.steps ?? [])
    .some(step => UPLOAD_STEP.test(step.name) && (step.status === "in_progress" || step.conclusion === "success"));
}

/** Whether a release should upload now, wait for an older one, or skip because testers already have a newer one. */
export async function turn(tag, runs, jobsOf) {
  const others = runs.filter(run => VERSION.test(run.head_branch) && run.head_branch !== tag);
  const newer = others.filter(run => compareVersions(run.head_branch, tag) > 0 && run.status !== "waiting");
  for (const run of newer) {
    if (uploadStarted(await jobsOf(run))) return { action: "skip", because: run.head_branch };
  }
  const older = others.find(run => compareVersions(run.head_branch, tag) < 0 && APPROVED_AND_RUNNING.includes(run.status));
  return older ? { action: "wait", because: older.head_branch } : { action: "upload" };
}

const sleep = seconds => new Promise(resolve => setTimeout(resolve, seconds * 1000));

export async function waitForTurn(tag, { listRuns, jobsOf, wait = sleep, log = console.log }) {
  for (let waited = 0; waited < GIVE_UP_AFTER_SECONDS; waited += POLL_SECONDS) {
    try {
      const { action, because } = await turn(tag, await listRuns(), jobsOf);
      if (action === "upload") return true;
      if (action === "skip") {
        log(`::warning::${because} has already gone to Google Play, so ${tag} wasn't uploaded. Its APK is on GitHub.`);
        return false;
      }
      log(`Waiting for ${because} to finish.`);
    } catch (error) {
      log(`::warning::Couldn't check the other releases, so trying again: ${error.message}`);
    }
    await wait(POLL_SECONDS);
  }
  throw new Error(`${tag} waited ${GIVE_UP_AFTER_SECONDS / 60} minutes for its turn to upload. Run this job again.`);
}

async function get(path) {
  const { GITHUB_API_URL, GITHUB_REPOSITORY, GH_TOKEN } = process.env;
  const response = await fetch(`${GITHUB_API_URL}/repos/${GITHUB_REPOSITORY}/actions/${path}`, {
    headers: { accept: "application/vnd.github+json", authorization: `Bearer ${GH_TOKEN}` },
  });
  if (!response.ok) throw new Error(`GitHub answered ${response.status} for ${path}`);
  return response.json();
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const go = await waitForTurn(process.env.TAG, {
    listRuns: async () => (await get("workflows/release-artefacts.yml/runs?event=release&per_page=50")).workflow_runs,
    jobsOf: async run => (await get(`runs/${run.id}/jobs`)).jobs,
  });
  appendFileSync(process.env.GITHUB_OUTPUT, `upload=${go}\n`);
}
