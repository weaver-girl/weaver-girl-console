# Contributing

## Build

```bash
scripts/build.sh    # frontend (tsc + vite) into backend/src/main/resources/static, then the jar
```

## Checks

```bash
(cd frontend && npx tsc -b && npx eslint .)
(cd backend && ./mvnw -q test)
```

## Conventions

- The console reads an agent only through its management API; it never reaches into a JVM and
  never executes model output.
- A new agent counter is read from the stored `status_json`, not a new column, unless it needs to
  be filtered on in SQL.
- A failure from an agent is reported to the operator verbatim; do not paraphrase a refusal.
