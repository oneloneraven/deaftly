# Coding standards

The standard this project's code, and every code review, is held to. Part 1
is how to review. Part 2 is the decisions already made here, so they aren't
silently reversed.

## Part 1: Review framework

### Personas

Adopt all of them at once; each surfaces issues in its own domain.

- **Platform specialist**: whether the code is idiomatic for the platform
  it runs on, its runtime limits, and its failure modes. Each stack section
  in Part 2 says what this persona checks.
- **Architecture generalist**: structure, data flow, the client-server
  boundary, API design (semantics, status codes, error shapes,
  idempotency), coupling between modules, and whether it will scale as
  features are added.
- **Software engineering principles**: single responsibility, unnecessary
  abstraction or premature generalisation, duplication that should be
  extracted (or extraction that's over-engineered for one caller),
  speculative code for requirements that don't exist, and cleverness where
  a simpler solution was available. SOLID, KISS, DRY, YAGNI,
  Tell-Don't-Ask, high cohesion and low coupling.
- **Quality and operations**: test coverage of what's actually risky,
  error handling (network failures, malformed input, races), validation at
  trust boundaries, secrets and whether anything sensitive could leak into
  a bundle or git history, deploy and rollback safety, and observability.
- **UI and UX**, where there's a UI: accessibility, responsive behaviour,
  loading, empty and error states, feedback for async actions, and visual
  consistency.

### Process

- Read the actual code. Don't infer from file names or assume best practice
  was followed.
- For each finding, cite the file and line, explain why it's a problem, and
  state the concrete risk if it's left.
- Severity:
  - **Blocking**: will break in production, or is insecure.
  - **Should-fix**: a real problem, not urgent.
  - **Worth considering**: opinion, lower confidence.
- Don't pad. If a persona has nothing significant, say so briefly.
- Where a fix isn't obvious, propose one concretely.
- Verify platform behaviour empirically where practical rather than trusting
  documentation alone.

### Output

Group findings by severity, then by persona. End with the top five things
to fix first and a short paragraph on what's done well.

## Part 2: Project standards

### Engineering

- Hold work to real rigour: the principles above applied while building,
  not just while reviewing. When the honest scope is bigger than the
  cheapest version, say so and let the owner choose.
- Validate whatever crosses a trust boundary: files read back from storage,
  saved state, camera frames and audio passed to native code, and intents.
- Let errors reach the boundary. Don't catch an error just to tidy it up;
  the boundary logs it once and the screen tells the user what happened.

### Logging

- Log an event and the type of any error, never what the user wrote, said or
  captured, at any level or in any build type.
- Use an error for something that needs looking at and a warning for a failure
  the app handled.

### Testing

- Test at the right layer: unit tests for logic, integration tests against
  the real runtime, device tests against the real app. Mock only
  states the real backend can't produce.
- A failing test is a bad test or a real bug. Never dismiss one as flaky.
- For anything user-facing, check it running, not just by reading the code.

### Accessibility

Every screen meets WCAG 2.2 AA, checked automatically and by hand in the light
and dark themes and at the largest font size.
### Comments and docs

- Code documents itself. The default is no comment.
- A comment is one line, for a "why" the code can't express: a platform
  workaround, a subtle invariant, a surprising behaviour. Never what the code
  does, and never how it got here. `./gradlew check` fails on a comment
  longer than one line.
- Anything longer goes in `docs/` or an ADR; history goes in commits and PRs.
- No sidecar notes files.
- A comment that no longer matches the code is a bug: fix or delete it in
  the same change. Cut any narrative comment you touch.
- Nothing users download contains comments.
- Docs describe the current state and link to ADRs for the reasons. Update
  them in the same PR as the change that makes them wrong.

### Security

- Keep the threat model current. It's in the private vault
  (`oneloneraven-vault/deaftly/threat-model.md`). A change that adds or moves a
  trust boundary updates it in a paired vault PR: a new host, an auth or
  session change, data exposed beyond its owner, a new processor, a new
  secret or CI permission.
- Secrets never enter git. Local secrets files are gitignored and treated
  as real.
- CI workflows declare least-privilege permissions and pin actions by commit
  SHA.
- Every job's `runs-on` is an exact image (`ubuntu-26.04`, `macos-26`), never
  a `-latest` label. Dependabot doesn't move it: when GitHub moves a
  `-latest` label to a new image, move every pin to that image by hand in
  one PR.

### Compose

Based on Android's guidance for [state](https://developer.android.com/develop/ui/compose/state-hoisting),
[side effects](https://developer.android.com/develop/ui/compose/side-effects),
[gestures](https://developer.android.com/develop/ui/compose/touch-input/pointer-input/understand-gestures)
and [architecture](https://developer.android.com/topic/architecture/recommendations).

- **Packages.** Each screen has its own package under `ui/`, and none imports
  from another screen's. What screens share goes in `ui/components`, or
  `ui/conversation` for parts of a chat. `ScreenBoundariesTest` checks this;
  the tour is the one exception, because its pictures are the app's screens.
- **State.** A screen's view model exposes one `StateFlow`, collected with
  `collectAsStateWithLifecycle`. Keep state at the lowest place that everything
  reading or changing it shares. Pass state and callbacks down, never a view
  model. A view model never holds an activity.
- **State that must survive.** Anything the user typed or chose survives
  Android closing the app: small inputs in `rememberSaveable` or
  `SavedStateHandle`, conversations in their encrypted file. Treat saved state
  that can't be read as empty.
- **Side effects.** A composable only describes the screen. Work that suspends
  goes in `LaunchedEffect`, keyed on what it uses; anything that needs undoing
  goes in `DisposableEffect`; work started by a tap uses
  `rememberCoroutineScope`. A long-lived effect or gesture reads its callbacks
  through `rememberUpdatedState`, or it keeps calling the old ones.
- **Input.** Use a component first, then `clickable`, `combinedClickable`,
  `selectable` or `toggleable`. They bring the label, focus and keyboard
  support with them. `pointerInput` is only for gestures none of those cover,
  and then the control needs its own keyboard and TalkBack route.

### Android toolchain

Platform persona for this stack: the activity and process lifecycle,
configuration changes and state restoration, what the app exposes to other
apps, what leaves the device, accessibility across font scales and themes,
and the APK's size and startup.

- **One entry point.** `./gradlew check` runs Spotless (ktlint), detekt,
  Android Lint, the unit and Robolectric tests, the Roborazzi screenshot
  comparison and a release build with R8. CI runs exactly that. Run it before
  pushing. A pull request that only changes `docs/`, `.claude/` or Markdown at
  the repo root skips it (`.github/scripts/docs-only.mjs`); pushes to `main`
  always run it.
- **Coverage is information, not a target.** Kover measures which code the
  tests run. On a pull request, the summary of the `Test` run lists the added
  or changed lines that no test runs, and the `coverage` artifact has the
  whole report. For the same report locally, run
  `./gradlew koverHtmlReportTested -Pcoverage`.
- **The CI scripts in `.github/scripts` are linted and formatted with Biome.**
  Run `npm ci` once there, then `npm run format` and `npm run lint`.
- **Versions live in `gradle/libs.versions.toml`**, and the Gradle wrapper
  pins its distribution by checksum. Dependabot updates both. Build scripts
  never hard-code a version, and every repository is declared once in
  `settings.gradle.kts`.
- **Every download is checked against `gradle/verification-metadata.xml`**,
  and the build stops if a checksum is missing or different. After changing a
  version, run this, then check that the file gained only what you expected
  and delete the old versions' entries:

  ```bash
  ./gradlew -g build/fresh-gradle --write-verification-metadata sha256 spotlessCheck detekt :app:processDebugResources :app:processReleaseResources :app:compileDebugUnitTestKotlin :core:test -Pcoverage
  ```

  It downloads everything again, which takes about 20 minutes, because Gradle
  leaves out some files it already has. A release build starts with no cache
  and would stop on them.

  Dependabot can't update the file, so its Gradle PRs fail until this is run
  on their branch.
- **Native libraries are pinned in `NativeLibraries.kt`**, by version and
  checksum. Dependabot can't see them, so `native-libraries.yml` checks every
  Monday and raises an issue for a new release or advisory. Close one to say
  no to it: the same one isn't raised again.
- **JDK 21 toolchain.** Gradle compiles with a JDK 21 toolchain whatever JDK
  runs it, so CI and development produce the same bytecode.
- **Two modules.** `:core` is pure Kotlin with no Android dependency: put
  logic there and test it with plain unit tests. `:app` holds the Android
  and Compose code. `:core` uses explicit API mode.
- **Format with ktlint through Spotless** (`./gradlew spotlessApply`), in
  the `ktlint_official` style. The ktlint rules are set in the root
  `build.gradle.kts`, because Spotless doesn't read `.editorconfig` for them.
  detekt runs with its default rules plus `config/detekt/detekt.yml`.
  Compiler warnings are errors.
- **Lint warnings are errors**, and the accessibility and security checks
  are errors in their own right. The checks that only say a newer version
  exists are off, because a new upstream release must not fail an unrelated
  PR. Don't suppress a lint issue without a comment saying why.
- **Test UI with Robolectric and Compose's test APIs** on the JVM. Use
  `accessibleComposeRule()`, which runs our own accessibility checks
  (`ScreenChecks`) on every screen a test shows, because Google's skip Compose
  screens on Robolectric. A test fails if a control has nothing for a screen
  reader to say, has a side under 24 dp, or is under 48 dp with another control
  inside the 48 dp around it, or if text has less contrast than WCAG AA asks
  for. The checks can't judge text on a gradient or a picture.
  `uncheckedComposeRule` leaves them out and needs a reason. `ComposeRulesTest`
  fails if a test uses a plain rule. Screenshot tests
  use Roborazzi; the reference images live in `app/src/test/screenshots`.
  When a UI change is intended, run `./gradlew recordRoborazziDebug`, look at
  every changed image, and commit them with the change. Screenshot the light
  and dark themes and a large font scale.
- **English variants are overrides.** `values/` is en-GB. `values-en-rUS`,
  `-rCA`, `-rAU`, `-rNZ` and `-rIE` hold only what differs, and
  `values-b+en+001` repeats the en-GB text of every key any of them overrides.
  Without it Android serves en-GB, en-IN and other English locales the nearest
  regional folder, so a British phone would show "Auslan". `SpellingTest`
  checks the spellings and that those locales resolve to the `values/` text, so
  add a key to `values-b+en+001` whenever a variant overrides it. Unit tests
  run as en-GB (`robolectric.properties`); a test that sets `qualifiers` states
  its locale (`en-rGB-w390dp-h844dp`) or it runs as en-US. Built-in templates
  follow the phone's locale until the user edits them
  (ADR-0005 (in the vault)).
- **Permissions are reviewed, not inherited.** The release build may only
  request what's in `config/permissions-allowlist.txt`
  (ADR-0011 (in the vault)). Adding
  one, including `INTERNET`, goes in the same PR as the feature that needs it,
  with an update to the threat model and record of processing. Backups
  and device transfer include only the template store and kept chats, through
  explicit rules (ADR-0012 (in the vault)).
- **Export nothing but the launcher activity.** Every other component sets
  `android:exported="false"`; a library component that would be exported is
  removed in the manifest with `tools:node="remove"`. Check the merged
  release manifest when a dependency changes.
- **Release builds** are minified and shrunk with R8 and signed. How the
  signing keys are held is kept in the private vault. `versionName` is the
  release tag without its `v` and `versionCode` is
  `major × 1,000,000 + minor × 1,000 + patch`, so each part stays below
  1,000. Nothing reads a version from a file; local builds are `0.0.0`. A
  keystore never enters the repository.
- **Verifying a change**: run it
  on an emulator (or a device), in the light and dark themes and at the
  largest font scale, with TalkBack on for anything interactive.
- **detekt 1.23** is the current stable line. It uses Gradle APIs that
  Gradle 10 removes, so move to detekt 2 once it's stable.
