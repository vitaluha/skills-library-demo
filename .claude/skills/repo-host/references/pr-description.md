# PR description (template)

```
## What

<one or two sentences, in the ticket's words>

Ticket: <KEY> (<ticket URL>)

## Changes

- <file>: <what and why>

## Deviations from the approved spec

<"None." or one line each>

## Tests

<command run> : <result>

## Reviewer checklist

- [ ] Error responses use ApiError with a code from ErrorCode
- [ ] Controller stays thin; no repository or entity in api/
- [ ] Tests named should<Outcome>When<Condition>, one per status
- [ ] No request bodies or DTOs in log lines
```

Keep it plain. No emojis, no marketing words.
