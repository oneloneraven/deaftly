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
signed APK and sends the build to Google Play's testing tracks. That makes
every release a beta: testers get it, and the website doesn't.

Several releases can be approved together. They build at the same time and
upload to Google Play one at a time, lowest version first. If a newer version
has already gone to Google Play, an older one keeps its APK on GitHub and
skips the upload.

## Releasing to everyone

Running `promote.yml` with a beta's tag sends that build to everyone, after
the owner approves it. It runs on the tag itself, because the `release`
environment only admits `v*` tags: `gh workflow run promote.yml --ref vX.Y.Z
-f tag=vX.Y.Z`. Engage starts it the same way, and recognises the run by its
name, `Promote vX.Y.Z`. Each run uses Promote as it was at that tag:

1. it gathers the notes of every approved beta since the last release to
   everyone, keeping each change once, and refuses a tag that isn't newer
   than that release;
2. it releases the same build to production on Google Play, with those notes,
   when `PLAY_PRODUCTION_ENABLED` is `true`;
3. it gives the tag's GitHub Release those notes and marks it as the latest
   release. Earlier betas stay pre-releases;
4. it asks deaftly.com to rebuild, so the download and What's new show the
   release to everyone.

Play allows 500 characters of notes. When the run releases to Play and the
merged notes are longer, it stops before changing anything; shorten the notes
on the GitHub Releases it gathers and run it again.

The tag is pushed with a short-lived token from the release GitHub App,
because a push made with the default `GITHUB_TOKEN` doesn't trigger other
workflows. The workflow never pushes to `main`, so branch protection is
unaffected. `workflow_dispatch` remains as a manual override.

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
