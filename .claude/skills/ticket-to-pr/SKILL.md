---
name: ticket-to-pr
description: Take one Linear ticket in this repo from "read the ticket" to an open pull request, with an approved spec in between. Use when the user names a ticket key (ORD-12) and asks for a plan, an implementation, or a PR, for example "show me the plan for ORD-12" or "implement ORD-12". Not for tickets in other repos, and not for reviewing or merging an existing PR.
---

# Ticket to PR

One workflow, eleven steps, two places where it stops. It owns the order of the steps.
The other skills own their systems: `linear-ticket` (the ticket), `spring-boot-api`
(how this team writes endpoints and tests), `repo-host` (branch, push, PR).

## Invocation modes

| Mode | Triggered by | Runs | Writes |
|---|---|---|---|
| ask | "what is ORD-12 about", "discuss ORD-12" | steps 1-4 | nothing |
| plan | "plan", "show me the plan", "spec" | steps 1-6, then STOP at the gate | nothing in the repo |
| code | "implement", "go ahead", "looks good, proceed" after a plan | steps 1-11 | a branch, commits, a PR |

If the request doesn't say, use **plan**. Code mode still stops at the gate (step 6)
unless the user approved a spec for this ticket earlier in this session.

## Steps

1. **Fetch the ticket** with the `linear-ticket` skill. Read the acceptance criteria. If there are none, STOP and ask for them.
2. **Research the repo.** Find the controller, service, exception handler and tests the change touches. Read them before planning. See [references/repository-research.md](references/repository-research.md).
3. **Check for blockers.** Blocking relations on the ticket, a branch for this key that already exists, uncommitted changes. Report any and STOP.
4. **Consult the standards.** Load `spring-boot-api` and plan against it. Don't answer convention questions from memory.
5. **Confirm repo and base branch.** Base is the branch `origin/HEAD` points to (`git symbolic-ref --short refs/remotes/origin/HEAD`) unless the ticket says otherwise.
6. **Write the spec and wait.** Use [references/implementation-spec.md](references/implementation-spec.md). End with: "Approval is needed before branching. Reply "go ahead" to start code mode." Then STOP. Nothing below this line runs without that approval.
7. **Branch** with `repo-host`: `<ticket-key-lowercase>-<short-slug>`. Move the ticket to "In Progress".
8. **Implement and write tests.** Follow the approved spec. Change files with the edit tool, one file at a time, so the person watching sees each diff; don't generate code with a script. If you have to deviate, say so before editing and record it for the PR.
9. **Run the targeted tests** (the classes the spec names, not the whole suite). If one fails, fix and rerun. After **two failed fix attempts, STOP**, show the failure, and ask. Don't try a third idea on your own.
10. **Check, commit, push.** Review your own diff, check the base branch hasn't moved, commit with the ticket key in the message, push with `repo-host`.
11. **Open the PR** with `repo-host`, using its description template and a reviewer checklist. Comment the PR link on the ticket and move it to "In Review" with `linear-ticket`.

## What NOT to do

- Never skip or delete a test to make the run pass.
- Never hardcode a credential or print one.
- Never open a PR from a branch you haven't pushed.
- Never merge, force-push, or change the ticket's status beyond "In Progress" / "In Review".
