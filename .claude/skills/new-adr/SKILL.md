---
name: new-adr
description: Record an architecture decision for this repo as an ADR in docs/adr and update the docs that depend on it. Use it when a change introduces, replaces or removes a technology, a pattern, a port, a setting or a cross-cutting rule.
---

# Write an ADR

## 1. Number and file

```bash
ls docs/adr | tail -3
```

Take the next free number; gaps from deleted ADRs stay unused. The file is `docs/adr/00NN-kebab-case-title.md`.

## 2. Content

Follow the existing records (e.g. `docs/adr/0026-web-apps-through-the-gateway.md`):

```markdown
# ADR-00NN: Title in sentence case

**Status:** Accepted. Extends ADR-00XX (topic). / Supersedes ADR-00YY.

## Context

What problem or need, what was there before, what prompted the change. Facts, no solution yet.

## Decision

* **The decision in bold**, then the details: names, ports, settings, classes.
* A table when items differ per app, service or environment.
* Choices the user made, stated as decisions. Rejected alternatives in one clause ("by host name, not by path: …").

## Consequences

* What gets better, what costs more, what to watch out for.
* **Not covered yet:** / **Possible next steps:** …
```

Style:
- plain, short sentences;
- code names in backticks;
- link other ADRs as `[ADR-0023](0023-authentication-and-authorization.md)`.

## 3. Update what depends on it

- **Earlier ADRs:** update the `**Status:**` line of the ADRs this one extends or supersedes.
- **README.md:** the stack table, the tool URL table, the project tree, the document index.
- **docs/configuration.md:** every new or changed setting (name, required, default, meaning).
- **docs/developer-guide.md:**
  - recipes that change;
  - the testing strategy table (new test classes);
  - a troubleshooting row for the new failure mode.
- **docs/architecture.md:** when the landscape or the way in changes.
- **Code:** Javadoc and config comments name the ADR (`docs/adr/00NN`).

## 4. Check

```bash
grep -rn "00NN\|<old name>" --exclude-dir=node_modules --exclude-dir=target --exclude-dir=dist .
```

Links to removed or renamed ADRs must be gone.
