# Changelog

All notable changes to **EspectralArcade** are documented here. The format is
based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this
project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0-rc.0] — 2026-06-20 (scaffold)

### Added

- **Empty project scaffold** mirroring `espectral_uhc` and `espectral_bingo` style:
  Gradle (Java 21, Paper 1.21.11, run-paper), `plugin.yml` with the
  `arcade.host` permission graph, `lang.yml` placeholder, `arenas.yml`
  placeholder, `signs.yml` placeholder, `CHANGELOG.md`, `README.md`,
  `GIT_BRANCH_POLICY.md`, `.gitignore`, `docs/PLAN_v1.0.0.md`.
- **Plan document** at `docs/PLAN_v1.0.0.md` mapping every datapack function
  to a planned Java class/method (171 functions across 7 namespaces).
- **Project structure** pre-created; implementation lands in the next release.

### Notes

- v1.0.0-rc.0 is a **scaffold-only** release — no game logic yet.
- v1.0.0 will be the feature-complete 1:1 datapack port.
- v1.0.1+ reserved for bug fixes.
- v1.1.0+ reserved for Phase 2 improvements (deferred).
