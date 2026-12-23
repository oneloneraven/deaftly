import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const OUR_FILE = /Lcom\/oneloneraven\/deaftly\/(?:[\w-]+\/)*(?:ComposableSingletons\$)?(\w+?)(?:Kt)?[$;]/g;

export function ourFiles(profile) {
  return new Set([...profile.matchAll(OUR_FILE)].map(([, file]) => file));
}

export function problems(committed, generated) {
  const had = ourFiles(committed);
  const has = ourFiles(generated);
  if (has.size === 0) return ["The generated profile names none of the app's own code"];
  return [
    ...[...has].filter(file => !had.has(file)).map(file => `${file} is used on the main journeys but isn't in the committed profile`),
    ...[...had].filter(file => !has.has(file)).map(file => `${file} is in the committed profile but isn't used any more`),
  ].sort();
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const found = problems(...process.argv.slice(2, 4).map(path => readFileSync(path, "utf8")));
  if (found.length > 0) {
    console.log(found.join("\n"));
    console.log("::error::The start-up profile is out of date. Commit the one in this run's baseline-profile artifact (docs/performance.md).");
    process.exit(1);
  }
  console.log("The committed start-up profile is up to date.");
}
