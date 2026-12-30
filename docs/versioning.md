# Versioning

## Releases are tags

The version lives in exactly one place: a `vX.Y.Z` git tag on the commit it
was cut from, with a GitHub Release on that tag. Nothing reads a version from
a file. Any `version` field a tool insists on (such as `package.json`) is an
inert placeholder that automation never writes.

Merging to `main` integrates a change. Nothing is released until a tag is
cut, and tags are cut automatically from the PR's release label.

## Release labels

Every PR needs exactly one label before it can merge. A required check
(`check-label`) enforces this.

- **`release: major`**: a breaking change to data or behaviour that would
  break or surprise someone already using it: an incompatible schema change,
  a removed feature, a change needing manual migration.
- **`release: minor`**: a new capability or a significant behaviour change
  that is backward compatible. Also, once, a substantial internal rewrite
  that's worth a line in the version history even though nobody using it
  would notice.
- **`release: patch`**: a bug fix, or any other change someone using it
  could see or feel that doesn't clear the minor bar: polish, copy, small
  refinements.
- **`release: none`**: only for changes that never reach users: docs,
  workflows, tests, debug-only code, editor and repo config. Nothing that's deployed, applied
  or built into what users run qualifies, however small. CI rejects
  `release: none` when any changed file is outside the allowlist in
  `.github/release-paths.json`, and always on paths that deploy on their own
  (such as infrastructure and database migrations).

The test is "would someone using this notice or need to know?" Any yes is at
least a patch.

## Cutting a release

When a labelled PR merges, `release.yml`:

1. reads the label (`none` stops here);
2. finds the latest `vX.Y.Z` tag and computes the next version;
3. tags the PR's own merge commit and pushes only the tag;
4. creates a GitHub Release, marked as a pre-release, whose body is the PR's
   "What's new" lines as `- ` bullets, nothing else. When the PR has no What's
   new lines (Dependabot PRs, or changes nobody will notice), the body is
   "- Behind-the-scenes improvements and security updates."

Once the owner approves the release, `release-artefacts.yml` attaches the
signed APK and keeps the Google Play bundle for 90 days. That makes every
release a beta anyone can install from GitHub. Nothing goes to Google Play or
the website yet. Several releases can be approved together.

## Sending a beta to the closed test

Running `promote-alpha.yml` with an approved release's tag sends its bundle to
Google Play's closed test (its Alpha track), after the owner approves it. Like
Promote, it runs on the tag itself: `gh workflow run promote-alpha.yml --ref
vX.Y.Z -f tag=vX.Y.Z`. It:

1. gathers What's new from every approved release since the one testers have,
   and refuses a tag that isn't newer than that;
2. uploads the bundle with those notes, newest first, leaving out any that
   don't fit in Play's 500 characters;
3. sends it for Google's review, or stops without changing anything if Google
   is still reviewing an earlier change. Sending another would start that
   review again;
4. keeps the full list as the `alpha-release` artifact, for Engage's email to
   the testers.

## Releasing to everyone

Running `promote.yml` with a beta's tag sends that build to everyone, after
the owner approves it. It runs on the tag itself, because the `release`
environment only admits `v*` tags: `gh workflow run promote.yml --ref vX.Y.Z
-f tag=vX.Y.Z`. Engage starts it the same way, and recognises the run by its
name, `Promote vX.Y.Z`. Each run uses Promote as it was at that tag:

1. it gathers the notes of every approved beta since the last release to
   everyone, keeping each change once, and refuses a tag that isn't newer
   than that release;
2. it releases the same build to production on Google Play when
   `PLAY_PRODUCTION_ENABLED` is `true`, with those notes. An urgent fix that
   hasn't been to the closed test has its bundle uploaded first, from the
   `play-bundle` artifact kept for 90 days. If Google is still reviewing an
   earlier change, this restarts that review with both changes in it. Play
   allows 500 characters, so longer notes become a link to
   deaftly.com/whats-new;
3. it gives the tag's GitHub Release those notes and marks it as the latest
   release. Earlier betas stay pre-releases;
4. it asks deaftly.com to rebuild, so the download and What's new show the
   release to everyone.

The tag is pushed with a short-lived token from the release GitHub App,
because a push made with the default `GITHUB_TOKEN` doesn't trigger other
workflows. The workflow never pushes to `main`, so branch protection is
unaffected. `workflow_dispatch` remains as a manual override.

## Changing only the marketing screenshots

A PR that only adds or changes captures in
`app/src/test/kotlin/com/oneloneraven/deaftly/ui/website/` is `release: none`. When it merges, `screenshots-changed.yml` asks the brand
repository to take the screens from that commit, with no tag, approval or
Promote. The brand repository then opens a PR on deaftly-website. The captures
show the app as it is on `main`, so before merging that PR, check that they
don't show anything still in beta.

## Database migrations: expand and contract

Where a project has a database, migrations run before the new code deploys,
so every migration must be safe for the code that's live right now.

- **Migrations are additive.** New tables, nullable or defaulted columns,
  indexes and non-destructive backfills are fine at any time.
- **Dropping or renaming takes two releases.** First release code that no
  longer needs the old table or column. Only then, in a later release, drop
  or rename it, with a first line saying why it's safe:
  `-- destructive-migration: nothing reads <table>.<column> since vX.Y.Z`.
- Record a restore point before migrating, where the platform offers one.
