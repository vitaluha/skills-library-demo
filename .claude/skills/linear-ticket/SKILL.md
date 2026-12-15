---
name: linear-ticket
description: Read and comment on Linear tickets (keys like ORD-12) through the bundled script. Use when a task names a ticket key, asks what a ticket says, or needs to post a comment or move a ticket to In Progress or In Review. Not for creating projects, teams or cycles, and not for GitHub issues.
---

# Linear tickets

Always go through `scripts/linear.py`. Don't write GraphQL or curl calls from memory:
the script pins the queries, and it never prints the API key.

## Setup check (once per session)

Run `python3 .claude/skills/linear-ticket/scripts/linear.py whoami`.
If it says `LINEAR_API_KEY is not set`, tell the user to export it in their shell and stop.
Do NOT ask for the key in the chat.

## Commands

| Task | Command |
|---|---|
| Read a ticket | `linear.py get ORD-12` (title, state, description, acceptance criteria, blockers) |
| Comment | write the comment to a file, then `linear.py comment ORD-12 --file /tmp/comment.md` |
| Move it | `linear.py state ORD-12 "In Progress"` or `"In Review"` |

## Rules

- Multi-line text goes in a file, never inline in the shell command.
- Read the ticket back after any write and check it landed.
- Only these two state changes. Never "Done": a merged PR does that.
