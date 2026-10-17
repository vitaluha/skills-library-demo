# skills-library-demo

A small, synthetic Spring Boot Orders API with one team-convention skill, and the
scripts that run the same coding-agent task with and without that skill.

It backs the **Skills Library** blog series on
[vitaliymatiyash.com/blog](https://www.vitaliymatiyash.com/blog/), which is the written
version of my Momentum Developer Conference 2026 talk, "Building a Skills Library:
Teaching AI Agents Your Org's Tribal Knowledge."

- Part 1: [Building a Skills Library](https://www.vitaliymatiyash.com/blog/ai-agent-skills-library.html), tag `article-01`
- Want to start your own library? The take-home kit from the talk is
  [skills-library-starter](https://github.com/vitaluha/skills-library-starter): a
  `SKILL.md` template, a small linter, a hook and the Demo 3 skills.

Everything here is made up for the series. No code, names or conventions come from
any employer.

## What is in here

| Path | What it is |
|---|---|
| `app/` | The Orders API: Spring Boot 3.5, Java 21, H2 in memory, Maven wrapper. `POST /api/orders` and `GET /api/orders`. |
| `docs/CONVENTIONS.md` | The team's rules. Several are deliberately not Spring defaults. |
| `skills/spring-boot-api/` | The skill: `SKILL.md` plus `references/api-conventions.md` and `references/testing.md`. |
| `checks/` | Harness tests used by the convention check: an ArchUnit copy and HTTP probes. |
| `scripts/check-conventions.sh` | Builds a checkout, runs its tests and the harness, prints JSON pass/fail per convention. |
| `scripts/capture.sh`, `capture-all.sh` | Run the agent task and save everything it did. |
| `scripts/measure-skill.sh` | Approximate token size of each part of the skill. |
| `tasks/` | Task prompts, identical in both modes. |
| `captures/<article>/` | Raw results of real runs, committed so you can check them. |

## Run the app and its tests

Needs JDK 21 or newer (developed on Temurin 25, compiled with `--release 21`). No
Docker. The wrapper downloads Maven on first use.

```bash
cd app
./mvnw test             # 15 tests: controller slices, service, ArchUnit layering rules
./mvnw spring-boot:run  # http://localhost:8080/api/orders
```

## The conventions and how they are checked

`docs/CONVENTIONS.md` is the rulebook. `scripts/check-conventions.sh [app-dir]` turns
it into a verdict per rule:

| Key | What passes |
|---|---|
| `compiles` | `./mvnw test-compile` succeeds |
| `tests_pass` | the checkout's own tests all pass |
| `endpoint_works` | `GET /api/orders/{id}` returns an order created through `POST` |
| `error_contract` | a missing order is a 404 whose body is exactly `{code, message, traceId}`, `code` is UPPER_SNAKE_CASE; one `@RestControllerAdvice`; no `ProblemDetail`, no `ResponseStatusException`, no hand-built 404 in a controller |
| `trace_id` | `X-Trace-Id` echoed on success and on error, generated when missing, equal to the error body's `traceId`; controllers don't handle it themselves |
| `layering` | ArchUnit: controllers don't touch `..domain..`, only services use repositories, DTOs are records; `@Valid` on request bodies |
| `exceptions` | ArchUnit: every application exception extends `DomainException` |
| `test_naming` | every test method matches `should<Outcome>When<Condition>` |
| `test_style` | AssertJ only (no JUnit `Assertions`, no Hamcrest); controller tests are `@WebMvcTest` |
| `logging` | log messages are `event key={}`, no concatenation, no request objects |

The probes and the ArchUnit copy live in `checks/` and are copied into the checkout
only while the check runs, so an agent that edits `ArchitectureTest` cannot hide a
violation. The output is deterministic: run it twice on the same tree and you get
the same JSON. On the base commit everything passes except `endpoint_works` and
`error_contract`, because the endpoint doesn't exist yet.

## The skill

`skills/spring-boot-api/SKILL.md` follows the [Agent Skills
specification](https://agentskills.io/specification): `name` and `description`
frontmatter, a short workflow, hard rules (MUST) and preferences (SHOULD), non-goals.
The detail sits in two reference files that the agent reads only when a step needs
them.

One choice to know about: the references show how to add a new error with a
different example (`SKU_DISCONTINUED`), not the not-found case the task asks for.
The error-body example (`ORDER_NOT_FOUND`) is the same one `docs/CONVENTIONS.md` uses.

```bash
scripts/measure-skill.sh   # chars, words, approx tokens (chars / 4) per part
```

## Reproducing the captures

Each capture runs Claude Code headless on one task and saves the raw transcript,
the diff, the test result, the convention verdict and the cost.

```bash
# once: a separate Claude Code config dir, so your own CLAUDE.md, skills,
# hooks and plugins don't leak into the runs
CLAUDE_CONFIG_DIR=~/.claude-skills-demo claude      # then /login, then /exit

# one run
scripts/capture.sh get-order-by-id baseline 1

# all of Part 1: 3 runs per mode, interleaved, then captures/article-01/summary.json
scripts/capture-all.sh article-01
```

How a run is set up (`scripts/capture.sh`):

- **Workspace.** `app/` exported from the `base-01` tag into a fresh git repo. The
  agent sees the application only: not `docs/CONVENTIONS.md`, not the skill source,
  not `checks/`, not earlier captures. It can still read the existing code, and the
  existing code follows the conventions.
- **Skill mode.** The skill is copied to `.claude/skills/spring-boot-api/`, where
  Claude Code discovers project skills, and committed into the workspace's base, so
  it is not part of the diff.
- **Same everything else.** Same prompt (`tasks/get-order-by-id.txt`), model
  (`claude-sonnet-5-5`), commit, tool allowlist and per-run budget cap
  (`--max-budget-usd 1.25`).
- **Skill invoked?** Read from the transcript: a `Skill` tool call naming
  `spring-boot-api`. Files the agent read from the skill folder are listed too.

Cost: each run is a real agent session. With a claude.ai login it counts against
your plan's usage; with an API key it is billed. The CLI reports `total_cost_usd`
(list-price equivalent) in `meta.json`.

**Status for `article-01`: captures not run yet.** When they are, `captures/article-01/`
holds `baseline/{1,2,3}`, `skill/{1,2,3}` and `summary.json`, and the repo gets the
`article-01` tag.

## License

MIT. See `LICENSE`.
