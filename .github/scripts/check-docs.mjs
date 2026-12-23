import { execFileSync } from "node:child_process";
import { existsSync, readFileSync } from "node:fs";
import { dirname, join, normalize } from "node:path";
import { fileURLToPath } from "node:url";

const ROOTS = [
  "app",
  "baselineprofile",
  "buildSrc",
  "config",
  "core",
  "docs",
  "gradle",
  "help",
  "licences",
  "third_party",
  "tools",
  "\\.github",
  "\\.claude",
];
const PATH = new RegExp(`^(?:${ROOTS.join("|")})/[\\w./-]+$`);
const TEST = /^([A-Z]\w*(?:Test|Benchmark))(?:\.(\w+))?$/;

export function docProblems(file, text, { files, exists, read }) {
  const problems = [];
  const prose = text.replace(/^```[\s\S]*?^```/gm, "");
  for (const [, target] of prose.matchAll(/\]\(([^)\s#]+)(?:#[^)]*)?\)/g)) {
    if (/^\w+:/.test(target)) continue;
    if (!exists(normalize(join(dirname(file), target)))) problems.push(`${file} links to ${target}, which doesn't exist`);
  }
  for (const [, code] of prose.matchAll(/`([^`\n]+)`/g)) {
    if (PATH.test(code) && !exists(code)) problems.push(`${file} names ${code}, which doesn't exist`);
    const [, name, method] = code.match(TEST) ?? [];
    if (!name) continue;
    const sources = files.filter(path => path.endsWith(".kt") && new RegExp(`class ${name}\\b`).test(read(path)));
    if (!sources.length) problems.push(`${file} names the test ${name}, which doesn't exist`);
    else if (method && !sources.some(path => read(path).includes(`fun ${method}(`))) {
      problems.push(`${file} names ${name}.${method}, which doesn't exist`);
    }
  }
  return problems;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const files = execFileSync("git", ["ls-files"], { encoding: "utf8" }).split("\n").filter(Boolean);
  const ignored = path => {
    try {
      execFileSync("git", ["check-ignore", "-q", path]);
      return true;
    } catch {
      return false;
    }
  };
  const cache = new Map();
  const read = path => cache.get(path) ?? cache.set(path, readFileSync(path, "utf8")).get(path);
  const exists = path => existsSync(path) || ignored(path);
  // Spike write-ups record what was true at the time, and third-party notes name files in other projects.
  const docs = files.filter(path => path.endsWith(".md") && !/^(docs\/spikes|third_party|tools)\//.test(path) && existsSync(path));
  const problems = docs.flatMap(file => docProblems(file, read(file), { files: files.filter(existsSync), exists, read }));
  for (const problem of problems) console.error(`::error::${problem}`);
  if (problems.length) process.exit(1);
  console.log(`${docs.length} documents checked`);
}
