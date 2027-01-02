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
4. **Verified.** User-facing changes have been run on an emulator or a phone, in the
   light and dark themes and at the largest font size, with TalkBack on for
   anything people interact with.
5. **Screened.** Any new dependency or vendor has been checked and recorded
   (ADR-0002 (in the vault)).
   Anything the app ships is listed with its licence in
   `licences/components.txt`, and `./gradlew updateLicencesPage` has rebuilt
   the Licences help page.
6. **Documented.** Docs and ADRs are updated where behaviour or a decision
   changed, and the diff adds no narrative comments.
7. **Website.** When a change renames a feature, changes what a feature does,
   or changes a screen that deaftly.com, the Google Play listing or the
   Instagram posts show, the PR links a deaftly-website PR or issue that
   brings the site's copy and screenshots into line, and a
   oneloneraven-brand issue for the Play listing and, where they're
   affected, the posts. The Play listing's text and framed screenshots live
   in the brand kit.
   deaftly.com pulls help, the version and What's new from releases, and the
   brand repository opens a deaftly-website PR when its screenshots change
   ([versioning](versioning.md#changing-only-the-marketing-screenshots)). Its
   other copy is changed by hand. When a shown screen changes, the brand kit
   re-renders the Play screenshots with
   `./gradlew capturePlayScreens -PoutDir=<folder>`.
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
