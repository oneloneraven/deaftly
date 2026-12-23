import assert from "node:assert/strict";
import { test } from "node:test";
import { EXPECTED, MAX_MEDIAN_MILLIS, problems } from "./check-startup.mjs";

const results = (...medians) => [
  { benchmarks: medians.map((median, i) => ({ name: EXPECTED[i], metrics: { timeToInitialDisplayMs: { median } } })) },
];

test("usual start-up times pass", () => {
  assert.deepEqual(problems(results(1174, 1177)), []);
});

test("a clearly slower start fails and says which one", () => {
  assert.deepEqual(problems(results(1174, MAX_MEDIAN_MILLIS + 1)), [`${EXPECTED[1]} took 2001 ms; the limit is 2000 ms`]);
});

test("a missing result fails", () => {
  assert.equal(problems([]).length, 2);
  assert.deepEqual(problems(results(1174)), [`${EXPECTED[1]} has no result`]);
});
