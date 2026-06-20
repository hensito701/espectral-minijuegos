# Git branch policy — Espectral Arcade

> **Owner workspace branch:** `agenticai`  
> **Do not use:** `main`, `master`, or any default branch owned by upstream.

## Rules

1. All harness work, evals, agent edits, and deploys build from **`agenticai`** only.
2. **Never** checkout, merge, rebase onto, push to, or PR into `main` / `master`.
3. Live eval branches: `eval/<case_id>` created **from** `agenticai`.
4. After evals, return to `agenticai`: `git checkout agenticai`.

## Remotes

`origin` → `https://github.com/hensito701/espectral-minijuegos.git` (private).  
Upstream `main` may exist for read-only comparison only — do not write to it.

## Version bump rule

Any commit that modifies files under `src/main/java/**` MUST also include a `version = '...'` change in `build.gradle` in the **same commit**. This is enforced by `.githooks/pre-commit` (see hook file). Rationale: a missing version bump makes the deployed JAR indistinguishable from the previous release, which makes attribution and audit hard.

Examples:
- `fix(anvilstorm): clamp fall damage to 1.0` MUST also bump `version = '1.0.0-rc.0'` → `1.0.0-rc.1`.
- `docs: update README` does NOT need a bump (no Java changes).
- `feat(spleef): add floor 4 bonus` MUST bump version (touches Java).

To install the hook once per clone:

```bash
git config core.hooksPath .githooks
chmod +x .githooks/pre-commit
```
