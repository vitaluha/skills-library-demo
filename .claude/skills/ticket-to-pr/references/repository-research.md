# Repository research (step 2)

- The app is in `app/`. Build and test from there: `cd app && ./mvnw -q test -Dtest=<Class>`.
- Read before planning: the controller under `api/`, the service under `service/`,
  `error/ErrorCode.java`, `error/GlobalExceptionHandler.java`, and the matching test classes.
- `docs/CONVENTIONS.md` is the human version of the `spring-boot-api` skill. Prefer the skill.
- Look for an existing exception or error code before adding one.
- Check `git status` and `git log -1 origin/<base>`; note both in the spec's warnings if anything is off.
