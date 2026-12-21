# Working in Deaftly

An app that helps deaf people communicate quickly with hearing people through text.

This file is an index. Each line is a rule; the linked doc has the detail.
Read a doc when the work touches it, not up front.

## Process

- Every change starts as a GitHub issue, then a branch, then a PR. Never commit to `main`: [workflow](docs/workflow.md).
- Branches are named by what the change does for users: `feature/`, `fix/`, `ci/`, `chore/`, `spike/`, `docs/`: [workflow](docs/workflow.md#branches).
- Open every PR as a draft with its `release:` label set at creation, then mark it ready: [versioning](docs/versioning.md).
- Work through the definition of done before marking a PR ready: [definition of done](docs/definition-of-done.md).
- Research and development spikes follow their own directive and definition of done, not just the general one: [research spikes](docs/spikes/README.md).
- Merge a PR yourself once it meets the definition of done and every check on it has passed, release PRs included; this is standing approval. Never merge with any check failing, cancelled or pending, required or not: [workflow](docs/workflow.md#pull-requests).
- Never force-push without asking first, every time. Update a pushed branch by merging `main`, not rebasing: [workflow](docs/workflow.md#git).
- Pace GitHub API mutations and never retry into a rate limit: [workflow](docs/workflow.md#github-api).
- Propose before building when there's an open design question; concrete fixes with clear direction go straight ahead: [workflow](docs/workflow.md#ways-of-working).
- Change only what was asked. Flag wider improvements and wait for an answer.

## Standards

- Code is reviewed against [coding standards](docs/coding-standards.md); hold it to the [engineering standards](.claude/skills/engineering-standards/SKILL.md).
- No comments by default; one line for a "why" the code can't express: [comments](docs/coding-standards.md#comments-and-docs).
- Privacy and data rules: [privacy](docs/privacy.md), [record of processing](docs/data-protection.md).
- ADRs, specs, plans, runbooks, the threat model and architecture docs are written in `oneloneraven-vault/deaftly/`, never here. Keep the threat model current whenever a trust boundary moves.
- Raise security-sensitive issues in `oneloneraven-vault`, not here. Never copy vault content into this repository, its issues, PRs or commits.
- Screen new dependencies and vendors: ADR-0002 (in the vault).
- Significant decisions get an [ADR](docs/adr/README.md).
- Visual and copy style: [brand style guide](docs/brand/style-guide.md). Brand changes (logo, icon, colour) wait for the owner's review.
- Verify before claiming anything works; report failures and unverified steps plainly.

## Working with Claude

- An Opus-class main session plans, decides and verifies; at most one Sonnet-class subagent does all delegated work, one at a time: [working with Claude](docs/working-with-claude.md).
- Memory is one fact per file with `MEMORY.md` as the index: [working with Claude](docs/working-with-claude.md#memory).

## Stack

- A native Android app in Kotlin with Jetpack Compose, built with Gradle (JDK 21) and checked with Spotless/ktlint, detekt, Android Lint, Robolectric and Roborazzi: [coding standards](docs/coding-standards.md#android-toolchain). Run `./gradlew check` before pushing; it's exactly what CI runs.
