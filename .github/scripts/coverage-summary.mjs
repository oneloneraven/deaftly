import { existsSync, readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

const SOURCE = /^(?:app|core)\/src\/main\/kotlin\/(.+)\.kt$/;

export function readCoverage(xml) {
  const files = new Map();
  for (const [, folder, body] of xml.matchAll(/<package name="([^"]*)">(.*?)<\/package>/gs)) {
    for (const [, name, lines] of body.matchAll(/<sourcefile name="([^"]*)">(.*?)<\/sourcefile>/gs)) {
      const covered = new Map();
      for (const [, number, hits] of lines.matchAll(/<line nr="(\d+)"[^>]*? ci="(\d+)"/g)) covered.set(Number(number), hits !== "0");
      files.set(`${folder}/${name}`, covered);
    }
  }
  return files;
}

// Kover also measures code that is only in debug builds.
export function onlyShipped(files, exists = existsSync) {
  return new Map([...files].filter(([path]) => ["app", "core"].some(module => exists(`${module}/src/main/kotlin/${path}`))));
}

export function addedLines(patch) {
  const added = [];
  let line = 0;
  for (const text of patch.split("\n")) {
    const hunk = /^@@ -\S+ \+(\d+)/.exec(text);
    if (hunk) line = Number(hunk[1]);
    else if (text.startsWith("+")) added.push(line++);
    else if (text.startsWith(" ")) line++;
  }
  return added;
}

export function ranges(numbers) {
  const found = [];
  for (const number of numbers) {
    const last = found.at(-1);
    if (last && number === last[1] + 1) last[1] = number;
    else found.push([number, number]);
  }
  return found.map(([from, to]) => (from === to ? `${from}` : `${from}-${to}`)).join(", ");
}

function untested(files, { filename, status, changes, patch }) {
  const source = SOURCE.exec(filename);
  if (!source || status === "removed" || changes === 0) return [];
  if (patch === undefined) return [`| \`${filename}\` | too large a change for GitHub to list |`];
  const covered = files.get(`${source[1]}.kt`) ?? new Map();
  const lines = addedLines(patch).filter(number => covered.get(number) === false);
  return lines.length > 0 ? [`| \`${filename}\` | ${ranges(lines)} |`] : [];
}

export function summary(files, changed) {
  const lines = [...files.values()].flatMap(covered => [...covered.values()]);
  if (lines.length === 0) throw new Error("The coverage report has no lines in it");
  const percent = ((100 * lines.filter(Boolean).length) / lines.length).toFixed(1);
  const total = `## Test coverage\n\nThe tests run ${percent}% of the app's ${lines.length.toLocaleString("en-GB")} lines of code. This is information, not a target.\n`;
  if (!changed?.some(({ filename }) => SOURCE.test(filename))) return total;
  const rows = changed.flatMap(file => untested(files, file));
  if (rows.length === 0) return `${total}\nThe tests run every line this PR adds or changes.\n`;
  return `${total}\nLines this PR adds or changes that no test runs:\n\n| File | Lines |\n|---|---|\n${rows.join("\n")}\n`;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const [report, changes] = process.argv.slice(2);
  const changed = changes && JSON.parse(readFileSync(changes, "utf8")).flat();
  console.log(summary(onlyShipped(readCoverage(readFileSync(report, "utf8"))), changed));
}
