# Espectral Arcade

Java plugin port of the **Espectral Arcade v1.6.0** datapack. Drops into the
swapper's `minijuegos` mode (server 68, GCPn2) alongside (or replacing) the
canonical datapack.

## Quick start

1. Build: `gradlew build`
2. Copy `build/libs/EspectralArcade-1.0.0.jar` to your server's `plugins/` folder.
3. Restart the server. The plugin loads the `minijuegos` world automatically.
4. Host right-clicks the **Minijuegos** lobby book to start a game.

## Min players

| Game | Min | Max |
|---|---|---|
| Anvilstorm | 2 | — |
| Spleef | 2 | — |
| Sumo | 2 | — |
| TNT Run | 2 | — |
| Chicken Hunt | 3 | 16 |
| eFIFA | 6 | 50 |

## See also

- [docs/PLAN_v1.0.0.md](docs/PLAN_v1.0.0.md) — design + datapack-to-plugin mapping.
- [CHANGELOG.md](CHANGELOG.md) — release history.
- [GIT_BRANCH_POLICY.md](GIT_BRANCH_POLICY.md) — branch policy (agenticai only).
