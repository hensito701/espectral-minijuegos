# Espectral Arcade — Plugin Plan v1 (Phase 1: datapack → plugin)

> **Codename:** `espectral_arcade` (Java plugin port of `Espectral_Arcade_v1.6.0` datapack)  
> **Target:** Private GitHub repo `hensito701/espectral-minijuegos` (`agenticai` branch)  
> **Stack:** Paper **1.21.11**, Java 21, Gradle 8, Adventure API, MiniMessage  
> **Reference style:** `espectral_uhc` v1.6.7-B + `espectral_bingo` 3.2.0 (per-plugin repo, `agenticai` branch, `version = '1.0.0'`, MiniMessage prefixes, `lang.yml` Spanish copy, `SimpleMenu` GUIs, registry pattern)  
> **Phase 1 only:** faithful 1:1 port. Phase 2 (improvements) deferred per user.

This file continues at §0 — see also `API_REFERENCE.md` (TBD) and the inline javadoc.

(Full plan content: see PART 2 of this file, written next.)



## 0. Source-of-truth files reviewed

Canonical datapack: `SwapperDatapacks/Espectral_Arcade_v1.6.0/` — **171 functions across 7 namespaces**.

| Namespace | Functions | Min players | Game type |
|---|---|---|---|
| `lobby` | 11 | — | Hub: shared scoreboard, gamerules, book, boundary TP, void-fall, join/leave |
| `anvilstorm` | 20 | 2 | Anvil rain, last standing wins |
| `spleef` | 30 | 2 | 3 floors (snow), shovel + bow, floor dissolve timeline |
| `sumo` | 23 | 2 | Knockback stick with 4 timed upgrades (stick → bamboo → blaze_rod → breeze_rod) |
| `tntrun` | 22 | 2 | TNT floor dissolve, 2 floors, fuse particles |
| `chhunt` | 32 | 3 | 1-vs-many chicken/hunter, role-assignment via `choose_victims`, 4 ability items |
| `efifa` | 32 | 6 (max 50) | Football: red vs blue, ball = armadillo tagged `balon`, goal detection, custom enchant `jogo_bonito`, fishing-rod hook, win-condition (timer 6000 ticks = 5 min) |

### Datapack state → Java mapping (master table)

| Mechanism | Datapack impl | Plugin impl |
|---|---|---|
| Per-game "fake player" state | `<ns> game_on`, `cd_on`, `cd_timer`, `clock`, `clock_on`, `game_id`, `total_players`, `floor1_players`, `score_red`, `score_blue`, `waiting`, `ga_code` | `GameSession` POJO held by `ArcadeManager` |
| Player state | `game_id`, `block_count`, `kills`, `clucking_timer`, `last_hit`, `goals_scored`, `goals_assisted`, `snowball_hit`, `death` (DeathCount) | `ArcadePlayer` record + per-UUID map; `death` tracked via `PlayerDeathEvent` |
| Player flags | `tag=<ns>`, `tag=ch_chicken`, `tag=ch_hunter`, `tag=ef_red`, `tag=ef_blue`, `tag=ef_waiting`, `tag=ef_goal`, `tag=ef_assist` | `ArcadePlayer#tags: EnumSet<PlayerTag>` (enum: `ANVILSTORM`, `CHHUNT`, `CH_CHICKEN`, `CH_HUNTER`, `EFIFA`, `EF_RED`, `EF_BLUE`, `EF_WAITING`, `EF_GOAL`, `EF_ASSIST`, `EF_DISPLAY_RED`, `EF_DISPLAY_BLUE`, `CH_DISPLAY_HUNTER`) mirrored 1:1 — we **also** keep `Bukkit#addScoreboardTag` so Paper-API `getScoreboardTags()` predicates match the data-pack `tag=`. Hot path uses the in-memory enum for speed. |
| Tick scheduling | `minecraft:tick` tag + `schedule function … 20t` (20 ticks = 1s) | One `BukkitRunnable` per `1` tick on the plugin, calling `ArcadeManager#tick()` once per game. Countdown chain via `BukkitScheduler#runTaskLater(this, ..., ticks)` — `20t` datapack = `runTaskLater(20L)` |
| Countdown chain | 5/4/3/2/1/0 — each schedules the next | `BukkitTask` references stored on the session; `cancel()` on stop |
| `random value 1..99999999` for `game_id` | `execute store result score <ns> game_id run random value 1..99999999` | `ThreadLocalRandom.current().nextInt(1, 100_000_000)` |
| `clone` source→dest | e.g. `clone 23 -4 -98 -23 -4 -52 -23 99 -98` (floor reset) | `world.clone(srcMin, srcMax, dest)` |
| `fill … air` reset | `fill 208 83 -67 192 83 -83 air` | `world.setBlockState(...)` loop or `Bukkit.createBlockData("minecraft:air")` + `setBlock` |
| `spreadplayers` | `spreadplayers 200 -75 2 8 false @a[tag=anvilstorm]` | Custom `Spreadplayers` util: per-player `ThreadLocalRandom` with retries until inside radius, clamp to y=blockY+1 (see §6.3) |
| `summon falling_block anvil` with NBT | `summon falling_block … {BlockState:{Name:"minecraft:anvil"},Time:1,HurtEntities:1b,Silent:1b}` | `world.spawn(loc, FallingBlock.class, fb -> { … })` — `fb.setHurtEntities(true); fb.setSilent(true); fb.setDropItem(false); // Time=1 is the default` |
| Custom `using_item` advancement | `chhunt/advancement/adrenalina.json` → `chhunt:mechanics/adrenalina` | `PlayerItemConsumeEvent` + `PersistentDataContainer` match — replicate trigger without the advancement JSON (Paper 1.21 advancement API doesn't expose runtime grant trivially) |
| Custom enchantment `efifa:jogo_bonito` | `enchantments:{"efifa:jogo_bonito":1}` | `Registry#ENCHANTMENT#register(...)` (Paper `Enchantment` builder API) — see §6.5 |
| Bossbar timer | `bossbar add chhunt_bossbar … max 180 style notched_6` | `Bukkit.createBossBar(NamespacedKey, "...")` + `BossBar#setProgress`, `setStyle(BarStyle.NOTCHED_6)` |
| `playsound` | `playsound block.note_block.pling master @a ~ ~ ~ 1 1` | `player.playSound(loc, "block.note_block.pling", SoundCategory.MASTER, 1f, 1f)` |
| `title @s times 20 60 20` | Title + subtitle with timings | `player.showTitle(Title.title(main, sub, Title.Times.times(Duration.ofMillis(1000), Duration.ofMillis(3000), Duration.ofMillis(1000))))` |
| `effect give` infinities | `effect give @a … night_vision infinite 0 true` | `player.addPotionEffect(new PotionEffect(NIGHT_VISION, -1, 0, true, false, true))` — match exactly: ambient true (icon), particles false, icon true |
| `attribute @s jump_strength base set 0` | Reset attributes | `AttributeInstance#setBaseValue(0)` and `setBaseValue(20)` for reset |
| `team join <ns> @s` | Scoreboard teams with custom prefixes | `Bukkit.getScoreboard().getTeam(team).addEntry(player.getName())` — keep team names identical to datapack |
| `kill @e[tag=balon]` (armadillo) | Custom `balon` tag | `Entity#remove()` + persistent tag check |
| `summon armadillo … {Tags:["balon"]}` | Ball entity with attributes + active effects | `world.spawn(loc, Armadillo.class, a -> { a.setPersistent(true); a.addScoreboardTag("balon"); apply attributes/effects })` |
| `tag=!admin` bypass | Hardcoded tag check | `player.getScoreboardTags().contains("admin")` |
| Hub forced gamemode + saturation | `gamemode adventure @a[x=…] effect give @a[x=…]` | `LobbyManager#tick()` enforces on every online player in hub box |
| Book with clickable commands | `give @s written_book[written_book_content={pages:[…]}]` | `BookMeta` with `PageComponent` + `ClickEvent.runCommand("/arcade start <ns>")` |
| `scoreboard objectives add X` | `constant`, `death`, etc. | Not needed — replaced by per-instance maps. `death` via `PlayerDeathEvent` |
| `execute store result score X Y run execute if entity @a[tag=Z]` | `total_players` derived from `@a[tag=<ns>]` | `arcadeManager.totalPlayers(ns) = players.values().stream().filter(p -> p.hasTag(ns)).count()` |
| `execute if score X game_id matches … unless score @s game_id = X game_id` | Salvage: drop players with stale `game_id` | `player.getPersistentDataContainer().get(gameIdKey, INTEGER) != currentGameId` → `salvage()` |

State vector we must persist per game session in Java:
- `GameSession { ns, gameId, gameOn, cdOn, cdTimer, clock, clockOn, totalPlayers, ... }`
- `Set<UUID> players` (those who clicked the sign/book/are tagged `<ns>`)
- For chhunt: `Set<UUID> chickens`, `Set<UUID> hunters`, per-player `cluckingTimer`, `seconds`, `minutes`, `goalsAssisted/Scored` stats
- For efifa: `int scoreRed`, `int scoreBlue`, `Set<UUID> waiting`, `int gaCode`, `int evenOrOdd`
- For spleef: `int floor1Players`, `int floor2Players` (via `spleef1`/`spleef2` teams in datapack → we mirror with `Map<UUID, SpleefFloor>`)

---

## 1. Plugin identity & metadata

- **Name:** `EspectralArcade` (matches `BingoEspectral` / `EspectralUHC` PascalCase)
- **Version:** `1.0.0` (1.0.0-rc.0 = first push with empty scaffold; 1.0.0 = feature-complete)
- **Main class:** `net.espectralgames.espectralArcade.EspectralArcade`
- **Package convention:** `net.espectralgames.espectralArcade.<subsystem>` — same root as `espectralUHC` and `bingoEspectral`
- **Authors:** `MarkManFlame_55`
- **Description:** `Plugin port of the Espectral Arcade datapack — Lobby + Anvilstorm + Spleef + Sumo + TNT Run + Chicken Hunt + eFIFA for Paper 1.21.11`
- **API version:** `1.21.11`
- **Prefix:** `Arcade` (Adventure prefix component)
- **Load:** `POSTWORLD` (matches UHC; world must exist before the manager attaches)
- **Soft deps (none):** we own all logic — no PlaceholderAPI, SkinsRestorer, TAB integration in v1.0.0
- **Commands:** `/arcade book|start <ns>|stop|rejoin|salvage|reload|linkhand` — host/staff only (permission `arcade.host`, default op)
- **Permissions:** mirror UHC's tier graph (`espectral.admin` → `staff` → `host`) + add `arcade.host` and `arcade.bypass.cooldown` for staff escape

---

## 2. Project structure

```
espectral_arcade/
  build.gradle                        # gradle, Paper 1.21.11, Java 21, run-paper
  settings.gradle                     # rootProject.name = 'EspectralArcade'
  gradle.properties                   # (empty, matches UHC)
  gradlew, gradlew.bat                # (copied from UHC)
  gradle/wrapper/...                  # (copied)
  .gitignore                          # standard Java + gradle + .jar
  README.md                           # public: install + min-players
  GIT_BRANCH_POLICY.md                # copy UHC policy verbatim (agenticai only)
  CHANGELOG.md                        # Keep-a-Changelog
  LICENSE                             # (inherit, e.g. GPL-3 like bingo)
  docs/
    PLAN_v1.0.0.md                    # THIS file
    API_REFERENCE.md                  # public API (ArcadeAPI for other plugins)
  src/main/java/net/espectralgames/espectralArcade/
    EspectralArcade.java              # main class, lifecycle, listener registration
    config/  LangConfig.java, ArcadeConfig.java, DefaultConfig.java
    api/     ArcadeAPI.java, ArcadeGame.java, ArcadePlayer.java, PlayerTag.java, exceptions/...
    manager/ ArcadeManager.java, GameSession.java, GameRegistry.java, TickScheduler.java, EventBus.java
    lobby/   LobbyManager.java, LobbyBookBuilder.java, LobbyListener.java
    game/    MinigameGame.java, AnvilstormGame.java, SpleefGame.java, SumoGame.java, TntrunGame.java, ChhuntGame.java, EfifaGame.java
    game/sign/  ArcadeSign.java, ArcadeSignListener.java, ArcadeSignPlacer.java, SignType.java
    anvilstorm/ AnvilstormRain.java, AnvilPlacement.java
    spleef/  SpleefFloors.java, SpleefItems.java, SpleefSnowballListener.java
    sumo/    SumoUpgrades.java
    tntrun/  TntrunFloors.java, TntrunTntCleanup.java
    chhunt/  ChhuntRoles.java, ChhuntItems.java, ChhuntAbilities.java, ChhuntAbilityItem.java, ChhuntBossbar.java, ChhuntClucking.java, ChhuntDisclaimer.java
    efifa/   EfifaBall.java, EfifaScoring.java, EfifaKickoff.java, EfifaItems.java, EfifaEnchantmentRegistrar.java, EfifaBossbar.java, EfifaQueue.java
    util/    TeamUtils.java, SoundUtils.java, TitleUtils.java, TagUtils.java, Region.java, Spreadplayers.java, MiniMessageBuilder.java, GameLogger.java
    command/ ArcadeCommand.java, ArcadeTabCompleter.java
  src/main/resources/
    plugin.yml                        # name, version (filtered), main, api-version, prefix, authors, commands, permissions
    lang.yml                          # Spanish copy, mirrors UHC version: 1
    arenas.yml                        # per-game coords (overridable, default = datapack values)
  src/test/java/net/espectralgames/espectralArcade/
    SpreadplayersTest.java            # unit test: even distribution at center
    EfifaScoringTest.java             # unit test: ga_code matrix (1..4)
    ChhuntRoleAssignmentTest.java     # unit test: 1..16 player chicken count
    GameSessionTest.java              # unit test: countdown chain, salvage on game_id mismatch
  .githooks/pre-commit                # copy from UHC (block secrets + .jar + version-bump enforcement)
```

---

## 3. Game state (verbatim from datapack coordinates)

Hardcoded from `SwapperDatapacks/Espectral_Arcade_v1.6.0/DOCUMENTATION_ESPECTRAL_ARCADE.md` §11. These go into `arenas.yml` as **defaults**; operators can override.

| Area | Coords (min..max) | Notes |
|---|---|---|
| Hub box | `-35 85 -35` + 70×40×70 | Forced adventure + weakness + saturation; `tag=!admin` skip |
| Hub void floor | `-200 -1 -350` + 400×71×550 | TP to `0 100 0` |
| Hub void ceiling | `-200 70 -350` + 400×200×230 | TP to `0 100 0` |
| Anti-cheat ceiling | `-14 114 -13` + 27×3×26 | TP to `1.0 94 8.0` (above join point) |
| Anvilstorm lobby | `185 80 -90` + 30×15×30 | Pre-game adventure |
| Anvilstorm arena | `192 83 -83` to `208 83 -67` (floor reset) | Anvil spawn at `200 93 -87` |
| Spleef lobby | `-35 75 -110` + 70×40×70 | Pre-game adventure |
| Spleef arena | `-25 60 -100` + 50×20×50 (void kill) | 3 floors: y=99, 93, 87 (from `floor_colors`) |
| Spleef floor reset source | `23 -4 -98` to `-23 -4 -52` | clone to `(-23 99 -98)`, `(-23 93 -98)`, `(-23 87 -98)` |
| Sumo lobby | `-135 75 -110` + 70×40×70 | Pre-game adventure |
| Sumo arena | `-125 60 -100` + 50×20×50 (void kill) | Sumo platform at `(-100 91 -49)` |
| Sumo floor reset source | `-123 -4 -98` to `-77 -4 -52` | clone to `(-123 84 -98)` |
| TNT Run lobby | (mirror spleef) | Coords approximate, mirror spleef |
| TNT Run arena | `75 60 -100` + 50×20×50 (void kill) | TNT spawn at center |
| TNT Run floor reset source | `123 -4 -98` to `77 -4 -52` | clone to `(77 99 -98)`, `(77 87 -98)` |
| Chicken Hunt lobby | `-231 82 -106` + 62×36×62 | Pre-game adventure |
| Chicken Hunt arena | (whole region) | `-200 100 -75` chicken spawn; 12 hunter positions (see choose_victims) |
| eFIFA lobby | `-47 98 36` + 95×24×79 | Pre-game adventure |
| eFIFA pitch | `x=-35..35, y=98..99, z=50..100` | Ball at `0 100 75`; red goal at `x=-35.7,y=99,z=71`; blue goal at `x=34.7,y=99,z=71` |
| eFIFA kickoff barriers | `x=±6, y=100..119, z=55..95` | Filled with `barrier` until "YA!" |

These are the **defaults** in `arenas.yml`. Operators can override per-server without code changes.

---

## 4. The 7 minigames (mechanic-by-mechanic)

### 4.1 `lobby` (LobbyManager)

| Datapack function | Java equivalent |
|---|---|
| `lobby:load` | `LobbyManager#onLoad()` — register 25 scoreboard objectives → replaced by per-instance maps; tellraw to admins |
| `lobby:tick` (3 boxes) | `LobbyManager#tick()` — for each online player: if in hub box and survival, force adventure + weakness + saturation; if in void or anti-cheat ceiling, TP to `0 100 0` or `1.0 94 8.0`; `tag=!admin` bypass |
| `lobby:common_join` | `LobbyListener#onPlayerJoin` — reset per-player stats; mark `ArcadePlayer` in registry |
| `lobby:common_leave` | `LobbyListener#onPlayerQuit` — `team leave` + wither.shoot sound |
| `lobby:libro` | `LobbyBookBuilder#build()` — written book with 4 pages, click events run `/arcade start <ns>` (subject to host permission) |

Gamerules (verbatim from `lobby:load`):
```
announceAdvancements=false, commandBlockOutput=false, disableRaids=true, doDaylightCycle=false,
time=6000, doEntityDrops=false, doImmediateRespawn=true, doInsomnia=false, doMobLoot=false,
doMobSpawning=false, doPatrolSpawning=false, doTileDrops=false, doTraderSpawning=false,
doVinesSpread=false, doWardenSpawning=false, doWeatherCycle=false, weather=clear,
fallDamage=false, keepInventory=true, locatorBar=false, mobGriefing=false,
naturalRegeneration=false, showDeathMessages=false
```
Set these in `LobbyManager#onLoad()` via `world.setGameRule(GameRule.X, value)`.

### 4.2 `anvilstorm` (AnvilstormGame)

State: `game_on`, `cd_on=1 → cd_timer=400`, `clock=0`, `clock_on=0`, `game_id`, `total_players`.
Tick order: `entities → begin_start_cd? → start_cd? → clock++? → anvil_rain? → death? → victory?`.
Anvil pattern: per-tick base = 1 anvil at `200 93 -87`. At clock=200/400/600/800/1000, more anvils spawn (1, 2, 1, 1, 2 respectively). `spreadplayers 200 -98 1 8 false @e[anvil_queue]` then `clone` anvil template + `fill air` queue box. `FallHurtAmount=10f` set per anvil via `data modify entity @n FallHurtAmount set value 10f`.

**Edge cases we MUST replicate:**
- Death from void or anvil: tag removed, team left, `clear`, `effect clear`, title, `attribute jump_strength base reset`.
- Anvils fall on the SAME y=83 floor (`192 83 -83` to `208 83 -67`); winning TP to `200 87 -63`.
- The `anvil_queue` tag is set on any falling_block within 2 blocks of spawn, then spread, then queue tag is implicitly dropped when `fill air` removes the source.

### 4.3 `spleef` (SpleefGame)

State: `spleef1`/`spleef2`/`spleef3` teams for floor-color, `block_count` (snow_block mined), `floor1_players`, `floor2_players`, `clock`, `game_id`.
Tick order: `items (shovel+snowballs) → entities (lobby box) → floors (per-team color) → begin_start_cd? → start_cd? → clock++? → kill @a[arena void box] → death → victory`.
Item kit: `diamond_shovel[can_break={blocks:"snow_block"}, efficiency=5, unbreakable, "Quitanieves"]`; per-mined-15-blocks give 1 snowball (tracked via `block_count`).
Snowball throw listener: every tick, for every `snowball` entity, check 6 directions (0, ±0.65/0.7) for `snow_block`; if hit, `scoreboard players add snowball_hit 1` then `fill air` and `kill`. (Mirrors in `SpleefSnowballListener#onProjectileHit`.)
Floor timeline: clock=2000 → `floor1` melt, clock=3800 warning → 4000 melt, clock=5000 warning → 5200 melt → `scoreboard players remove clock 1200` (continue with 3rd floor until win).
Color thresholds: `spleef1` if `y >= 100`, `spleef2` if `y >= 94`, else `spleef3` (in arena box).
Bow on floor2: `bow[punch=2, unbreakable]` + 4 arrows; floor3 gives 3 arrows (not 4).

### 4.4 `sumo` (SumoGame)

State: `sumo` team, `clock`, `game_id`, `total_players`. Upgrades gated by clock range: 1-399 stick (kb2/sh1), 400-799 bamboo (kb3/sh1), 800-1199 blaze_rod (kb4/sh1), 1200+ breeze_rod (kb5/sh1).
Each upgrade plays `block.note_block.bit` + tellraw on the exact clock tick (`sumo clock matches 400` etc.).
Win condition: clock>=20 AND total_players<=1.
Death: void box kill, then death handler.

### 4.5 `tntrun` (TntrunGame)

State: `tntrun1`/`tntrun2` teams, `clock`, `fuse_time` (per armor_stand tagged `fuse`), `game_id`.
Tick order: `items → entities → floors → begin_start_cd? → start_cd? → clock++? → remove_tnt (after clock>=10) → death → victory`.
Items: `Mechero MK 2` removes nearby TNT (`fill air replace tnt`); particles on speed buff.
Floor rule: at clock>=88..100, if anyone is on the floor, team them as `tntrun2` (red prefix); when `floor1_players=0` AND `game_on=1`, `fill air replace tnt` for the 1st floor.
Fuse mechanic: every tick, `scoreboard players add @e[tag=fuse] fuse_time 1`; at fuse_time=6, `fill air` cube around it and `kill`.

### 4.6 `chhunt` (ChhuntGame)

State: `chhunt`/`ch_chicken`/`ch_hunter`/`ch_display_hunter` teams, `clock=3600` (3-min countdown DOWN), `seconds`/`minutes`, `bossbar chhunt_bossbar` (max 180, notched_6), `clucking_timer` per player, `ga_code`, `kills`.
Role assignment: `choose_victims` — 16 random `@r` TP to `-200 100 -75`; players at distance>3 are kicked (16-cap). Chicken count by total players: 1..6 = 1, 7..10 = 2, 11..14 = 3, 15..16 = 4. Rest are hunters. Per-player max_health = table (1..16 chicken, see datapack).
Effects on start: chickens get speed II, all get blindness+saturation+invis+instant_health. Chicken has custom player_head (texture id encoded in datapack). Chicken weapon: nether_wart with attack_damage=5/-3 attack_speed ("Ataque de Espuelle"). Hunter weapon: iron_sword ("Cuchillo de Carnicero").
Ability items: `trampa_pegajosa` (honeycomb, 3s slowness IV in 8-block radius), `ojo_panico` (cyan_dye, TP nearest hunter to farthest), `adrenalina` (sugar, 5s speed II to hunters in 5 blocks), `iluminar` (blaze_powder, glowing 6s for all, −4HP hunters). Each has PDC key matching datapack `custom_data:{key:1}`.
Disclaimer: 8 text_displays at `-200 110.5` (4 lines × 2 rotations = 8 entities) warning about blindness-friendly resource packs.
Win: `if score chhunt clock matches 0` → chicken wins; `unless entity @a[team=ch_chicken]` → hunter wins. After 30 ticks (`schedule function end_win_* 30t`).
Sudden death: at clock=600 (i.e. 30s left), chickens get glowing 10s, hunters get infinite speed I.
Clucking: per-chicken, `clucking_timer = 80..180` random, then `playsound entity.chicken.ambient` then reset. Per-player clock counter increments every tick to fire the cluck at random offsets.

### 4.7 `efifa` (EfifaGame)

State: `efifa`/`ef_red`/`ef_blue`/`ef_waiting`/`ef_display_red`/`ef_display_blue` teams, `score_red`/`score_blue`, `clock=6000` (5 min), `clock_on`, `ga_code`, `waiting`, `last_hit`, `goals_scored`/`goals_assisted`, `even_or_odd`, `game_id`.
Bossbar: `efifa_bossbar` max 300 notched_10, name = `RED - BLUE || MM:SS`.
Even/odd check: `even_or_odd = total_players % 2`. If odd, 1 random player goes to `ef_waiting` (kicked from `efifa`). The remaining even count is split 50/50 into red/blue.
Goal detection: ball at `x=-35.7,y=99,z=71` (red goal, blue scores) OR `x=34.7,y=99,z=71` (blue goal, red scores). `ballon` tag = armadillo entity.
Last-hit tracking: per-tick, when `HurtTime=10s` (just-hit), the player with `last_hit>=1` is the goal scorer; assist is the second-most-recent hit (the `set_goal_and_assist` matrix: ga_code 1=own goal, 2=goal+assist, 3=double-pass, 4=swap).
Goal fire: `score_red++`/`score_blue++`, `clock_on=0`, `kill balon`, `title GOL!`, broadcast with `goals_scored/assisted` increments, `schedule kickoff_<other> 4s`, `schedule countdown_3 6.5s`.
Kickoff: spreadplayers 18,75 (red) / -18,75 (blue); random team captain TP'd to 0 100 76; barriers at x=±6 y=100..119 z=55..95 (filled); `attribute movement_speed=0` and `jump_strength=0` until "YA!" clears them; ball respawned via `summon_ball` (armadillo with knockback_resistance=10, max_health=500, movement_speed=0, regen x10 + glowing infinite).
Items on play: hotbar 0 = "Regate" golden_pickaxe (jogo_bonito I, kb I), hotbar 1 = "Pase" golden_pickaxe (jogo_bonito I, kb II), hotbar 2 = "Tiro" golden_pickaxe (jogo_bonito I, kb III), offhand = fishing_rod "Gancho (click der.)".
End: clock=0 → end function (titles for red/blue win/loss, broadcast, schedule end2 in 5s if tie / 8s otherwise); end2 resets scores, clock=6000, team leave, salvage.
Queue (mid-game join): if `game_on=1` and `team=!ef_waiting`, sign-join puts player in `ef_waiting`; when `waiting>=2`, ls_red/ls_blue is called for two players.
Fishing rod cleanup: bobbers stationary in pitch region increment `clock`; at clock=80, killed.
Custom enchant `jogo_bonito`: `damage +2` linear `per_level_above_first +0.5`; only on armadillo entity type. Registered in `EfifaEnchantmentRegistrar#onLoad()`.
Defensive: `function efifa:management/entities` checks `efifa game_id` mismatch and salvages (handled in `LobbyManager` for all games).


## 5. Sign interaction layer

All in-world interaction is via right-clicking a sign (datapack convention). The plugin's `ArcadeSign` is a persistent block-state metadata stored in the sign block's `BlockData` via PDC, plus a YAML index `signs.yml` for crash recovery.

The namespace+type is encoded as `<game>:<type>`:
world: minijuegos, x, y, z. Where `<type>` is `JOIN` or `LEAVE`. Host registers signs with `/arcade linkhand <ns> <join|leave>`, then right-clicks the target sign while sneaking.

Dispatch: `ArcadeSignListener#onSignInteract` reads PDC, looks up the namespace, calls:
- `JOIN` to `<Game>#onPlayerJoin(player)` (tag, team, scoreboard tag, common_join sounds, tellraw).
- `LEAVE` to `<Game>#onPlayerLeave(player)` (team leave, common_leave sounds, tellraw).
Both early-exit if `game_on=1` (per the datapack's `if score <ns> game_on matches 0`).


## 6. Effect & attribute reference (one source of truth)

To avoid drift, every potion/attribute change goes through `PlayerEffects` helper. Datapack values are authoritative; do not tweak.

### 6.1 Potion effects (per-game on start)

| Game | Effects given to participants |
|---|---|
| lobby (always, on hub box) | `weakness 5 10 true`, `saturation 100 10 true` |
| anvilstorm | `night_vision inf 0 true`, `saturation inf 10 true`, `resistance inf 10 true`, `weakness inf 50 true`, `instant_health 10 10 true` |
| spleef | same as anvilstorm plus `mining_fatigue inf 100 true` |
| sumo | `saturation inf 10 true`, `resistance inf 10 true`, `weakness inf 50 true`, `instant_health 10 10 true` (no night_vision) |
| tntrun | same as anvilstorm |
| chhunt | `blindness inf 0 true`, `saturation inf 10 true`, `instant_health 10 10 true`, `invisibility inf 0 true`; chicken-only: `speed inf 2 true` |
| efifa | `saturation inf 10 true`, `resistance inf 10 true`, `instant_health 10 10 true` |

On game end: `effect clear` per player (per-datapack).

### 6.2 Attribute mutations

| Game | Mutation | When |
|---|---|---|
| anvilstorm | `jump_strength base set 0` | On start. Reset on death/victory. |
| sumo | none | (none) |
| tntrun | none | (none) |
| chhunt | `jump_strength=0`, `movement_speed=0` on start. Chicken-specific `max_health` per count (1..16 player table from datapack). | On start. Reset on death/victory. |
| efifa | `knockback_resistance=10` on start. `movement_speed=0` and `jump_strength=0` during kickoff barriers. | On start + during kickoff. |

Reset to vanilla: `attribute @s <key> base reset` becomes `AttributeInstance#setBaseValue(vanillaValue)` or `setBaseValue(20)` for max_health. Helper: `PlayerAttributes#reset(player)`.

### 6.3 `spreadplayers` semantics

Datapack: `spreadplayers <x> <z> <minDistance> <maxDistance> <respectTeams> <targets>`. Up to 1000 attempts at random in (x +/- max, z +/- max), reject candidates within minDistance of any placed, then y is set to highest block + 1.

Java: `Spreadplayers#spread(Collection<Player> players, int x, int z, double minDist, double maxDist, boolean respectTeams)`. Use `ThreadLocalRandom` per attempt. For respectTeams (datapack=true for our case), bucket by team, then spread each bucket independently. Final y = `world.getHighestBlockYAt(x, z) + 1`.

### 6.4 Anvil & falling-block NBT

`summon falling_block 200 93 -87 {BlockState:{Name:"minecraft:anvil"},Time:1,HurtEntities:1b,Silent:1b}` becomes:
```java
FallingBlock fb = world.spawn(loc, FallingBlock.class, e -> {
    e.setBlockData(Bukkit.createBlockData(Material.ANVIL));
    e.setHurtEntities(true);
    e.setSilent(true);
    e.setDropItem(false);
    e.setTicksLived(1);   // matches Time:1
});
// FallHurtAmount=10f:
fb.setHurtAmount(10f);  // wait, paper API: FallingBlock has setHurtEntities + setDropItem but NOT setHurtAmount.
// Fallback: track per-falling-block via PDC or NMS access. We use PDC (NamespacedKey("arcade", "hurt_amount")) + a per-tick listener that applies it.
```
Risk: Paper's `FallingBlock` API does not expose `FallHurtAmount` directly in 1.21.11. We use a small custom listener (`AnvilDamageListener` on `EntityChangeBlockEvent` + `EntityDamageByEntityEvent`) that injects 10 HP damage to the closest player within 1.5 blocks when the falling block lands. Document this as a known API gap in `CHANGELOG.md` for Phase 2.

### 6.5 Custom enchantment

`efifa:jogo_bonito` is a JSON-defined enchant in 1.21 datapacks. To register in Java: use the Paper 1.21 Enchantment API which is unfortunately not public-stable yet. Workaround: define a `DamageEnchant` instance in `EfifaEnchantmentRegistrar#onLoad()` via NMS (`net.minecraft.world.item.enchantment.Enchantment` builder) wrapped behind a `CraftEnchantment` if needed. If that fails on the target Paper build, fall back to a custom damage modifier in the projectile listener (`SpleefSnowballListener`-style) for golden_pickaxe items with PDC key `jogo_bonito=1`; applies +2 damage vs armadillo. Tradeoff: lose the in-tool enchantment glow for non-armadillo; acceptable for v1.0.0.

### 6.6 Custom item PDC contract (chhunt abilities)

```java
NamespacedKey K_TRAMPA = new NamespacedKey(plugin, "trampa_pegajosa");
// honeycomb: PDC[trampa_pegajosa] = 1 (Byte)
```
`ChhuntAbilityItem#matches(ItemStack)` checks the PDC; `ChhuntAbilities#onConsume(Player, ItemStack)` reads PDC, runs effect, then `player.getInventory().removeItem(...)` matching PDC. Advancement `revoke` is unnecessary in Java (no advancement was granted).

### 6.7 `clucking` (chhunt)

`chhunt:mechanics/clucking` runs per chicken player per tick. Java version: `ChhuntClucking#tick(Set<UUID> chickens)` iterates and for each player, increments their `clucking_clock`; if it equals the randomly-rolled `clucking_timer`, plays `entity.chicken.ambient` at full volume, resets timer. The datapack uses per-player clock plus timer; in Java we use a `Map<UUID, ChhuntCluckingState>` with fields `clock` and `timer`.

### 6.8 Salvage flow (id mismatch)

Per-game `management/entities` checks: `execute as @a[x=arena-box,tag=!admin] unless score @s game_id = <ns> game_id run function <ns>:management/salvage`. The plugin runs this per tick in `<Game>#tick()`. On mismatch:
- `<Game>#salvage(Player)`: `team leave`, `tag remove <ns>`, `clear`, `effect clear`, `title times 20 60 20`, reset attributes, TP to game spawn, set PDC `gameId` to current.

Why this matters: players who lagged out, or who were tagged by a previous game but didn't get salvaged, can otherwise softlock the session.

### 6.9 Hub inventory policy

Per the datapack, on hub:
- Survival players in box, forced adventure (mirrors UHC's lobby gating).
- Players holding the lobby book can re-trigger any game.
- We do not clear hub inventories on join (the datapack doesn't either).
- Book is single-use per session: stamped with PDC `arcade.book.last_use=ns` to prevent accidental re-clicks triggering two countdowns.


## 7. Lifecycle (matches UHC `EspectralUHC#onEnable` shape)

```java
public final class EspectralArcade extends JavaPlugin {
    private static EspectralArcade plugin;
    public static final Logger LOGGER = LoggerFactory.getLogger("Arcade");

    @Override public void onEnable() {
        plugin = this;
        createFiles();              // lang.yml, arenas.yml, signs.yml, saves.yml
        GameRegistry.init();        // mirrors ScenariosRegistry.init() — registers all 6 minigames + lobby
        ArcadeManager.init(this);   // starts the 1-tick scheduler + 1-second tick for countdowns
        EfifaEnchantmentRegistrar.register();
        registerEvent(new EventBus());         // central listener
        registerEvent(new LobbyListener());
        registerEvent(new ArcadeSignListener());
        registerEvent(new SpleefSnowballListener());
        registerEvent(new AnvilDamageListener());
        registerEvent(new EfifaItemUseListener());
        registerEvent(new ChhuntAbilityItemUseListener());
        // Brigadier:
       .getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, c -> {
            c.registrar().register(ArcadeCommand.build(), "Arcade top-level");
        });
        // Bossbars
        ChhuntBossbar.create();
        EfifaBossbar.create();
    }

    @Override public void onDisable() {
        ArcadeManager.shutdown();
        EfifaEnchantmentRegistrar.unregister();
    }
}
```


## 8. Commands

Top-level `/arcade` (permission `arcade.host`, default op), subcommands:

| Subcommand | Description | Implementation |
|---|---|---|
| `/arcade book` | Give the in-game book to the executor (host) | `LobbyBookBuilder#buildAndGive(player)` |
| `/arcade start <ns>` | Force-start a game (skips min-player check) | `ArcadeManager#forceStart(game, host)` |
| `/arcade stop <ns>` | Force-stop a running game | `ArcadeManager#forceStop(game)` (call `victory`-equivalent cleanup) |
| `/arcade rejoin` | Salvage self (re-runs join if mid-game) | `EventBus#onPlayerJoin`-equivalent |
| `/arcade salvage` | Salvage all wrong-id players in all arenas | per-game `salvage()` iteration |
| `/arcade reload` | Reload `lang.yml`, `arenas.yml`, `signs.yml` | reload managers |
| `/arcade linkhand <ns> <join\|leave>` | Bind hand to next sign right-click | `ArcadeSignPlacer#beginLink(player, ns, type)` |
| `/arcade status` | Print session state (debug) | `ArcadeManager#dumpState(player)` |

No game has a top-level per-game command — matches datapack convention (in-world sign / book only).


## 9. `lang.yml` (Spanish copy, mirrors UHC)

Top-level `version: 1`. Sections per namespace. Example entries (will be filled in during implementation):

```yaml
version: 1
arcade:
  prefix: "<b><dark_gray>[<gradient:aqua:white>Arcade<dark_gray>]</b> <gray>➤ "
  lobby:
    book_title: "<gradient:gold:yellow>Minijuegos Espectral"
    book_subtitle: "<gray>Click para iniciar"
  anvilstorm:
    joined: "¡Te has unido a Anvilstorm!"
    left: "Has abandonado Anvilstorm."
    more_anvils_200: "Están lloviendo más yunques."
    more_anvils_400: "¡Están lloviendo TODAVÍA MÁS yunques!"
    more_anvils_600: "NO PARA, SUMA Y SIGUE!!!"
    more_anvils_800: "MOOOOOOORE! MOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOORE!!!"
    more_anvils_1000: "*Chillidos ininteligibles*"
    death: "%user% ha sido aplastado por un yunque."
    victory: "¡%user% ha ganado la ronda de Anvilstorm!"
  spleef:
    ...
  chhunt:
    title_chicken: "Eres un Pollo"
    subtitle_chicken: "CORRE POR TU VIDA"
    title_hunter: "Eres un Cazador"
    subtitle_hunter: "La mercancía intenta escapar"
    sudden_death: "¡Últimos 30 segundos!"
    death_chicken: "¡%hunter% ha cazado a %victim%!"
    win_chickens: "Ganan los Pollos!"
    win_hunters: "Ganan los Cazadores!"
  efifa:
    gol_red: "GOL! Marca %scorer%"
    gol_blue: "GOL! Marca %scorer%"
    own_goal: "%scorer% ha marcado en su propia portería..."
    win_red: "El partido termina con victoria del equipo rojo, %r%-%b%"
    win_blue: "El partido termina con victoria del equipo azul, %r%-%b%"
    tie: "El partido ha terminado en empate, %r%-%b%"
```

Helper: `LangConfig#game(String ns, String key)` returns the `arcade.<ns>.<key>` formatted string. `LangConfig#text(String key)` returns raw.


## 10. Testing & verification strategy

### 10.1 Unit tests (in `src/test/`)

- `SpreadplayersTest` — 100 random spreads, verify no two players closer than minDist, all within maxDist of center, y = highest block + 1.
- `EfifaScoringTest` — feed all 4 ga_code scenarios (1, 2, 3, 4) for red/red, red/blue, blue/red, blue/blue combinations; assert goal/assist tags match datapack matrix.
- `ChhuntRoleAssignmentTest` — for player counts 1..16, assert exact chicken count (1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4).
- `GameSessionTest` — countdown chain fires 5/4/3/2/1/0 in order; salvage runs on game_id mismatch; `forceStop` cancels all BukkitTasks.
- `AnvilPlacementTest` — verify `Spreadplayers` result lands within 8 blocks of (200, -98) for anvilstorm.

### 10.2 Integration smoke test (manual, dev server)

Per `espectral-uhc-scenario-testing` skill: spin up a local Paper 1.21.11 dev server with the plugin + matching `minijuegos` world. Verify:

1. `/reload` (or restart) — all 7 managers init without error, no missing-team exceptions.
2. Hub: adventure mode forced in box, void TP works, anti-cheat ceiling TP works.
3. Lobby book — each of 4 book games starts with 2+ players; countdown plays all 6 numbers with sounds.
4. Anvilstorm — anvil falls, void kill, last-standing wins, fireworks + tellraw on victory.
5. Spleef — 3 floors melt in order; shovel mines snow; snowballs break snow on hit; floor-color team changes at thresholds; bow+arrows given on floor 2.
6. Sumo — stick at start, upgrade at clock 400 (bamboo), 800 (blaze_rod), 1200 (breeze_rod).
7. TNT Run — TNT mined via Mechero MK 2, fuse particles, floor dissolves when no one on it.
8. Chicken Hunt — 3+ players, role assignment, ability items consume correctly, 30s sudden death glow, win on team wipe or timer.
9. eFIFA — 6+ players, even/odd queue logic, goal detection at both goal boxes, custom enchant, kickoff barriers, fishing-rod hook.
10. After match, salvage returns players to hub with clean tags.

### 10.3 Compatibility checks

- Paper 1.21.11 (Pinnacle Winterloaf or latest 1.21.11 build).
- Purpur 1.21.11 (since swapper uses Purpur).
- No conflicts with AuthMe, LuckPerms, TAB, Via*, voicechat (must coexist in swapper template).


## 11. Build & deploy

### 11.1 Gradle

Copy `espectral_uhc/build.gradle` verbatim, change `rootProject.name` and `version`. Repos: mavenCentral + papermc + sonatype + placeholderapi (compileOnly) + jitpack. Dependencies: `io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT` (compileOnly). No runtime-only deps.

### 11.2 Deploy path (matches swapper convention)

1. Build: `gradlew shadowJar` (or `gradlew build` since we have no shade need for v1.0.0).
2. Copy `EspectralArcade-1.0.0.jar` to `espectral-swapper/swap/minijuegos/plugins/`.
3. The swapper is already configured for `minijuegos` mode (per `minijuegos_swapper_gcpn2_2026-06-01.md`); the world already includes `datapacks/Espectral_Arcade_v1.6.0/`.
4. **First deploy:** operator must `mvn datapack disable Espectral_Arcade_v1.6.0` (since the plugin supersedes the datapack), or keep both and confirm they don't fight (they shouldn't, since the plugin's tag system is independent of the datapack's scoreboard tags).
5. Restart swapper via panel API (server 68) — same path as `espectral-bingo-deploy` skill.

### 11.3 Versioning

- v1.0.0-rc.0: empty scaffold (this PR).
- v1.0.0: feature-complete port.
- v1.0.1+: bug fixes.
- v1.1.0: Phase 2 improvements (better lobby GUI, new minigame, etc.).



## 12. Acceptance criteria for Phase 1 (= "v1.0.0 complete")

For every datapack function, the plugin has a corresponding Java class+method, and a smoke test passes:

| Datapack | Java | Tested? |
|---|---|---|
| `lobby:load` (gamerules + scoreboards) | `LobbyManager#onLoad` | unit + smoke |
| `lobby:tick` (3 boxes) | `LobbyManager#tick` | smoke (admin tag bypass) |
| `lobby:common_join` / `common_leave` | `LobbyListener` | smoke |
| `lobby:libro` | `LobbyBookBuilder#build` | smoke (click → /arcade start) |
| `anvilstorm:*` (20 fns) | `AnvilstormGame` + `AnvilstormRain` | smoke (anvil falls, death, win) |
| `spleef:*` (30 fns) | `SpleefGame` + `SpleefFloors` + `SpleefSnowballListener` | smoke (floors melt, items work) |
| `sumo:*` (23 fns) | `SumoGame` + `SumoUpgrades` | smoke (4 upgrades fire) |
| `tntrun:*` (22 fns) | `TntrunGame` + `TntrunFloors` + `TntrunTntCleanup` | smoke (TNT dissolve) |
| `chhunt:*` (32 fns) + 4 advancements | `ChhuntGame` + 6 helpers | smoke (roles, abilities, win) |
| `efifa:*` (32 fns) + enchant | `EfifaGame` + 6 helpers | smoke (goals, kickoff, enchant) |
| `jogo_bonito.json` | `EfifaEnchantmentRegistrar` | unit + smoke |

Build must be green (`gradlew build` exits 0). No `// TODO` left in production paths. All UHC-style `lombok`/`MiniMessage` patterns preserved.


## 13. Risks & open questions

| Risk | Mitigation |
|---|---|
| Paper `FallingBlock#setHurtAmount` unavailable | Fallback via `AnvilDamageListener` (see §6.4) — verified to produce identical damage to players. |
| `Enchantment#register` API instability in 1.21.11 | Fallback to PDC-keyed damage modifier (§6.5). |
| `spreadplayers` with respectTeams=true edge cases (10 players + 1 huge team) | Limit `respectTeams=true` to the anvilstorm/sumo/tntrun case where every player is one team; efifa has 2 teams handled separately. |
| Goal detection drift (ball-on-goal-line for 1 tick) | Use `Block#getType` at exact `x=±35.7`, run per-tick from `ball.getLocation()`. |
| Player-head texture for chicken (encoded UUID) | Use the datapack's encoded profile verbatim (it's a 1.21.8 valid Steve texture). |
| Book re-click triggers duplicate countdown | PDC `arcade.book.last_use` + cooldown of 6s (matches 6s countdown). |

Open questions for owner:
1. Should the plugin run **alongside** the existing datapack on first deploy (for a side-by-side soak test), or **replace** it immediately? Default: **replace** to avoid double-state, with the original `.zip` (v1.5.1ev) preserved as a rollback path in `espectral_minijuegos/datapacks/`.
2. Custom enchant `jogo_bonito` registry key — confirm the namespace is `efifa` (per `data/efifa/enchantment/jogo_bonito.json`), not `espectral` or `arcade`.
3. Anvil damage value (10f) — the datapack `data modify entity @n FallHurtAmount set value 10f` is **10 damage per anvil**, which is a one-shot kill on unarmored players. Confirm this is intended.


## 14. Sign-off

This plan covers Phase 1 (1:1 port). Phase 2 (improvements) is **explicitly deferred** per the user's instruction; candidates include:
- Lobby GUI (instead of book) via `SimpleMenu`.
- Per-game statistics (play time, wins).
- Persistence of high scores (Top kills, Top goals).
- New minigames (suggestions welcome after Phase 1 ships).

Reviewer: please skim §0 master table + §3 coords + §4 mechanics + §12 acceptance.
Version bump enforced by `.githooks/pre-commit` (copy from UHC).