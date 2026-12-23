import { mkdirSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

export const PLAY_NOTES_LANGUAGE = "en-GB";
export const PLAY_NOTES_LIMIT = 500;
export const PLAY_NOTES_LINK = "See what's new in this version at deaftly.com/whats-new";

/** The release's What's new as Google Play shows it, or a link to the website when it's over Play's limit. */
export function playNotes(notes) {
  const text = notes.replace(/\r\n/g, "\n").trim().replace(/^- /gm, "• ");
  return [...text].length > PLAY_NOTES_LIMIT ? PLAY_NOTES_LINK : text;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const folder = process.argv[2];
  mkdirSync(folder, { recursive: true });
  const text = playNotes(process.env.RELEASE_NOTES);
  writeFileSync(join(folder, `whatsnew-${PLAY_NOTES_LANGUAGE}`), text);
  console.log(`Notes for Google Play:\n${text}`);
}
