# Issue tracker: Linear

Tickets and specs for this repo live in **Linear**. Operate through the `mcp__linear__*` tools.

- **Where**: team `Trellium`, Initiative `¡Wey Ya!`. Every ticket carries the label `repo:wey-ya`.
- **Spec**: a Linear Project under the Initiative. **Tickets**: issues in that Project, ordered with native `blockedBy`.
- **Language**: Linear content is written in Spanish; everything in this repo (docs, commits, PRs) is in English.
- **Closing**: a PR body that starts with `Closes TRE-<n>` closes its ticket on merge. Close by hand only tickets without a PR.

## GitHub Issues: the public inbox

Users of the app report problems in GitHub Issues (`samumirandam/wey-ya`). Samu moves each one to Linear by hand.

- Create tickets in Linear, including for a bug you find yourself.
- Read a report with `gh issue view <number> --comments`.
- Write to a GitHub issue only to link its Linear ticket. The issue stays open until the fix ships.

## Pull requests as a triage surface

**PRs as a request surface: no.** _(`/triage` reads this flag.)_

## When a skill says "publish to the issue tracker"

Create a Linear issue as described under **Where**.

## When a skill says "fetch the relevant ticket"

Retrieve the Linear issue by its identifier, `TRE-<n>`.
