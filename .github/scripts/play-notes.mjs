import { NOTES_LIMIT } from "./google-play.mjs";

export const WHATS_NEW_LINK = "See what's new in this version at deaftly.com/whats-new";

const length = text => [...text].length;

/** The notes as Google Play shows them, or a link to the website when they're over Play's limit. */
export function playNotes(notes) {
  const text = notes.trim().replace(/^- /gm, "• ");
  return length(text) > NOTES_LIMIT ? WHATS_NEW_LINK : text;
}

/** As many changes as fit in Play's limit, newest first, because the website doesn't list test builds. */
export function testerNotes(changes) {
  let text = "";
  for (const change of changes.toReversed()) {
    const longer = `${text}${text && "\n"}• ${change}`;
    if (length(longer) <= NOTES_LIMIT) text = longer;
  }
  return text;
}
