---
name: repo-host
description: Branch, push and open pull requests for this repo on GitHub with the gh CLI, in this team's format. Use when a workflow needs a branch for a ticket, a push, or a PR with a description and reviewer checklist. Not for merging, releases, or reviewing someone else's PR.
---

# Repo host (GitHub)

## Base branch

The base is the branch `origin/HEAD` points to in this clone: `git symbolic-ref --short refs/remotes/origin/HEAD`
(strip `origin/`). Don't ask the GitHub API for the default branch; teams point clones at release branches.

## Branch

`git switch -c <ticket-key-lowercase>-<short-slug>` from an up-to-date base:
`git fetch origin <base>` first, and branch from `origin/<base>`.

## Push

`git push -u origin <branch>`. Never `--force`. If the push is rejected, stop and report.

## Pull request

1. Write the description to a file from [references/pr-description.md](references/pr-description.md).
2. `gh pr create --base <base> --head <branch> --title "<KEY>: <ticket title>" --body-file <file>`
3. Print the PR URL. Don't request reviewers, don't add labels, don't merge.

## Rules

- The PR title starts with the ticket key, so the ticket links to it.
- Every deviation from the approved spec goes in the description, under its own heading.
- Never merge, never enable auto-merge, never push to the base branch.
