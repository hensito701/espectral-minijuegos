# Espectral pre-commit hooks (EXEC_8)

Repo-local guards run before every commit:

1. **Structural** — forbidden extensions, banned runtime filenames, 1 MB size cap.
2. **Secrets** — regex scan on added lines only; allow-list suppresses placeholders.

## Enable (once per clone)

```sh
git config core.hooksPath .githooks
chmod +x .githooks/pre-commit
```

## Extend

| File | Purpose |
|------|---------|
| `secret-patterns.txt` | One ERE pattern per line (`#` comments OK) |
| `secret-patterns-allow.txt` | If a hit line also matches here, it is ignored |
| `forbidden-extensions.txt` | Staged file extensions blocked in **this** repo |

Override max staged file size: `PRECOMMIT_MAX_BYTES=2097152 git commit …`

Optional: if `gitleaks` is on `PATH` and finishes within ~500 ms, its output is appended to failures.

## Bypass (not recommended)

```sh
git commit --no-verify
```
