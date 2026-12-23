import assert from "node:assert/strict";
import { test } from "node:test";
import { ourFiles, problems } from "./check-profile.mjs";

const HUB = "HSPLcom/oneloneraven/deaftly/ui/hub/HubScreenKt;->HubScreen(I)V\n";
const HUB_LAMBDA = "Lcom/oneloneraven/deaftly/ui/hub/ComposableSingletons$HubScreenKt$lambda$1;\n";
const CHAT = "Lcom/oneloneraven/deaftly/ui/chat/ChatViewModel$state$1;\n";
const ANDROID = "Landroidx/compose/runtime/Composer;\n";

test("each of our files counts once, however many of its classes are named", () => {
  assert.deepEqual([...ourFiles(HUB + HUB_LAMBDA + CHAT + ANDROID)], ["HubScreen", "ChatViewModel"]);
});

test("a profile that covers the same files is up to date, whatever else differs", () => {
  assert.deepEqual(problems(HUB + CHAT, CHAT + HUB_LAMBDA + ANDROID), []);
});

test("a new file and one that has gone are both named", () => {
  const found = problems(HUB, CHAT);
  assert.equal(found.length, 2);
  assert.match(found[0], /ChatViewModel is used on the main journeys/);
  assert.match(found[1], /HubScreen is in the committed profile/);
});

test("an empty generated profile is a problem", () => {
  assert.equal(problems(HUB, ANDROID).length, 1);
});
