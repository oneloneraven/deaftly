# Definition of done

A PR is ready for review when every item holds. The PR template carries the
same list.

Research and development spikes also have their own definition of done,
which their plans and results must meet: [research spikes](spikes/README.md).

1. **Tracked.** An issue exists, the branch is linked to it and named with
   the right prefix, and the issue is on the board ([workflow](workflow.md)).
2. **Reviewed.** The diff has had a `/code-review` run against the
   [coding standards](coding-standards.md), and every blocking and
   should-fix finding is fixed. A finding is skipped only if it's wrong or
   out of scope, never because it's small.
3. **Tested.** New or changed behaviour is covered at the right layer and
   the test suite passes.
4. **Verified.** User-facing changes have been driven in a browser, in light
   and dark themes, at desktop and phone widths.
5. **Screened.** Any new dependency or vendor has been checked and recorded
   (ADR-0002 (in the vault)).
6. **Documented.** Docs and ADRs are updated where behaviour or a decision
   changed, and the diff adds no narrative comments.
7. **Website.** When a change renames a feature, changes what a feature does,
   or changes a screen that deaftly.com, the Google Play listing or the
   Instagram posts show, the PR updates the Play listing in
   `fastlane/metadata/android/en-GB/` itself, and links a deaftly-website PR
   or issue that brings the site's copy and screenshots into line and, where
   the posts are affected, a oneloneraven-brand issue for them.
   deaftly.com pulls only help, the version and What's new from releases;
   its other copy and its screenshots are copied by hand. When a shown
   screen changes, regenerate the Play screenshots with
   `./gradlew capturePlayScreens`.
8. **Clean.** Nothing the change replaced is left behind: no unused exports,
   styles, fixtures, scripts or tests.
9. **Labelled.** The PR has the right release label ([versioning](versioning.md)).
10. **Announced.** Every PR that makes a release has a "What's new" heading,
   with one plain sentence per change someone using Deaftly will notice,
   written for them: each line becomes a bullet in the release notes. Leave
   it empty only when they won't notice anything. CI fails a released PR
   without the heading (`require-release-label.yml`), so a body written with
   `--body-file`, which skips the template, has to include it
   ([versioning](versioning.md#cutting-a-release)).
