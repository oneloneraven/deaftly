import { globSync, readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

// CI emulator runs in December 2026 had medians from 809 to 1,362 ms; the phone's own target is measured separately.
export const MAX_MEDIAN_MILLIS = 2000;
export const EXPECTED = ["coldStartWithoutCompilation", "coldStartWithBaselineProfile"];

export function problems(results) {
  const medians = new Map(results.flatMap(({ benchmarks }) => benchmarks).map(b => [b.name, b.metrics.timeToInitialDisplayMs?.median]));
  return EXPECTED.flatMap(name => {
    const median = medians.get(name);
    if (!Number.isFinite(median)) return [`${name} has no result`];
    return median > MAX_MEDIAN_MILLIS ? [`${name} took ${Math.round(median)} ms; the limit is ${MAX_MEDIAN_MILLIS} ms`] : [];
  });
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const files = globSync(`${process.argv[2]}/**/*-benchmarkData.json`);
  const found = problems(files.map(file => JSON.parse(readFileSync(file, "utf8"))));
  for (const problem of found) console.log(`::error::${problem}`);
  if (found.length > 0) process.exit(1);
  console.log("Cold start is within its limit.");
}
