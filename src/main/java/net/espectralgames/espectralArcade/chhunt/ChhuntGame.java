package net.espectralgames.espectralArcade.chhunt;

import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadePlayer;
import net.espectralgames.espectralArcade.api.PlayerTag;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.manager.GameSession;
import net.espectralgames.espectralArcade.util.TeamUtils;
import net.espectralgames.espectralArcade.util.TitleUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * Main entry point for the Chicken Hunt minigame.
 *
 * <p>Public method shape: {@code onStart} / {@code tick} / {@code onEnd} /
 * {@code onPlayerJoin} / {@code onPlayerLeave} / {@code onSalvage}.
 */
public final class ChhuntGame {

    public static final int STARTING_CLOCK = 3600;

    public ChhuntGame() {
        EspectralArcade.getPlugin().registerGame(this);
    }

    public void onStart(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null) return;

        int newId = ThreadLocalRandom.current().nextInt(1, 100_000_000);
        session.gameId = newId;

        session.gameOn = true;
        session.clockOn = false;
        session.clock = STARTING_CLOCK;
        session.totalPlayers = session.players.size();
        session.chickens.clear();
        session.hunters.clear();

        ChhuntBossbar.create(mgr.plugin);

        World world = mgr.plugin.getServer().getWorld(mgr.config.worldName());
        if (world == null) {
            EspectralArcade.LOGGER.warn("chhunt onStart: world '{}' missing", mgr.config.worldName());
            return;
        }
        Location lobbySpawn = mgr.arenas.chhuntChickenSpawn();
        ChhuntDisclaimer.spawn(world, lobbySpawn);

        ChhuntRoles.chooseVictims(session, mgr);

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.getInventory().clear();
            p.getInventory().setArmorContents(new org.bukkit.inventory.ItemStack[4]);
            p.setGameMode(GameMode.ADVENTURE);
            p.setBedSpawnLocation(lobbySpawn, true);

            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, Integer.MAX_VALUE, 0, true, true, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, Integer.MAX_VALUE, 9, true, true, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH, 10, 9, true, true, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, Integer.MAX_VALUE, 0, true, true, true));

            AttributeInstance js = p.getAttribute(resolveJumpStrengthAttribute());
            if (js != null) js.setBaseValue(0);
            AttributeInstance ms = p.getAttribute(Attribute.MOVEMENT_SPEED);
            if (ms != null) ms.setBaseValue(0);
        }
        for (UUID id : session.chickens) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, Integer.MAX_VALUE, 1, true, true, true));
        }

        scheduleCountdown(session, mgr);
        ChhuntItems.giveKit(session, mgr);

        session.cdOn = false;
        session.cdTimer = -1;
    }

    public void tick(GameSession session, ArcadeManager mgr) {
        if (session == null || mgr == null || !session.gameOn) return;

        ChhuntClucking.tick(session, mgr);
        ChhuntBossbar.tick(session, mgr);

        if (session.clockOn) {
            if (session.clock == ChhuntSuddenDeath.TRIGGER_CLOCK) {
                ChhuntSuddenDeath.activate(session, mgr);
            }
            if (session.clock == 0) {
                onEnd(session, mgr, true);
                return;
            }
        }

        boolean chickensAlive = anyAlive(session.chickens);
        boolean huntersAlive  = anyAlive(session.hunters);
        if (!chickensAlive && huntersAlive) { onEnd(session, mgr, false); return; }
        if (!huntersAlive  && chickensAlive) { onEnd(session, mgr, true);  return; }

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            if (p.isDead() || p.getHealth() <= 0.0) {
                if (session.chickens.contains(id)) {
                    deathChicken(session, mgr, id);
                } else if (session.hunters.contains(id)) {
                    deathHunter(session, mgr, id);
                }
            }
        }
    }

    public void onEnd(GameSession session, ArcadeManager mgr, boolean chickensWin) {
        if (session == null || mgr == null) return;

        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;

            AttributeInstance mh = p.getAttribute(Attribute.MAX_HEALTH);
            if (mh != null) mh.setBaseValue(20.0);
            AttributeInstance js = p.getAttribute(resolveJumpStrengthAttribute());
            if (js != null) js.setBaseValue(0.7);
            AttributeInstance ms = p.getAttribute(Attribute.MOVEMENT_SPEED);
            if (ms != null) ms.setBaseValue(0.1);

            p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.8f, 1.0f);
        }

        Component title = Component.text(
                chickensWin ? "Ganan los Pollos!" : "Ganan los Cazadores!",
                NamedTextColor.WHITE, TextDecoration.BOLD);
        TitleUtils.show(Bukkit.getOnlinePlayers().stream()
                        .filter(p -> session.players.containsKey(p.getUniqueId()))
                        .collect(Collectors.toList()),
                title);

        mgr.plugin.getServer().sendMessage(chickensWin ? winChickensBanner() : winHuntersBanner());

        session.gameOn = false;
        session.clockOn = false;
        session.clock = STARTING_CLOCK;
        session.gameId = -1;

        Location tp = mgr.arenas.chhuntChickenSpawn();
        tp = new Location(tp.getWorld(), -200, 108, -75, 180, 0);
        for (UUID id : session.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            TeamUtils.clearPlayerTeams(p);
            p.getInventory().clear();
            p.getInventory().setArmorContents(new org.bukkit.inventory.ItemStack[4]);
            for (PotionEffect eff : p.getActivePotionEffects()) {
                p.removePotionEffect(eff.getType());
            }
            p.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH, 1, 9, true, true, true));
            if (tp.getWorld() != null) p.teleportAsync(tp, PlayerTeleportEvent.TeleportCause.PLUGIN);

            ArcadePlayer ap = mgr.player(id);
            if (ap != null) {
                ap.removeTag(PlayerTag.CHHUNT);
                ap.removeTag(PlayerTag.CH_CHICKEN);
                ap.removeTag(PlayerTag.CH_HUNTER);
                ap.removeTag(PlayerTag.CH_DISPLAY_HUNTER);
                ap.removeScoreboardTag(PlayerTag.CHHUNT);
                ap.removeScoreboardTag(PlayerTag.CH_CHICKEN);
                ap.removeScoreboardTag(PlayerTag.CH_HUNTER);
            }
            p.removeScoreboardTag(PlayerTag.CHHUNT.tag());
            p.removeScoreboardTag(PlayerTag.CH_CHICKEN.tag());
            p.removeScoreboardTag(PlayerTag.CH_HUNTER.tag());
        }
        session.chickens.clear();
        session.hunters.clear();
        ChhuntClucking.resetAll(session, mgr);

        if (session.bossbar != null) session.bossbar.removeAll();
    }

    // ===============================================================
    //  onPlayerJoin / onPlayerLeave / onSalvage
    // ===============================================================
    //  onPlayerJoin / onPlayerLeave / onSalvage
    // ===============================================================

    public void onPlayerJoin(GameSession session, ArcadeManager mgr, Player p) {
        if (session == null || mgr == null || p == null) return;

        TeamUtils.join(p, "chhunt");

        ArcadePlayer ap = mgr.player(p.getUniqueId());
        if (ap == null) {
            ap = ArcadePlayer.of(p);
            mgr.players.put(p.getUniqueId(), ap);
        }
        ap.addTag(PlayerTag.CHHUNT);
        ap.addScoreboardTag(PlayerTag.CHHUNT);
        p.addScoreboardTag(PlayerTag.CHHUNT.tag());
        session.players.put(p.getUniqueId(), ap);

        p.playSound(p.getLocation(), Sound.ENTITY_CHICKEN_AMBIENT, 0.7f, 1.0f);
        p.sendMessage(Component.text()
                .append(Component.text("[", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text("Chicken Hunt", NamedTextColor.RED, TextDecoration.BOLD))
                .append(Component.text("]", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text(" \u00A1Te has unido a Chicken Hunt!", NamedTextColor.GREEN))
                .build());
    }

    public void onPlayerLeave(GameSession session, ArcadeManager mgr, Player p) {
        if (session == null || mgr == null || p == null) return;
        if (session.gameOn) return;
        TeamUtils.clearPlayerTeams(p);
        ArcadePlayer ap = mgr.player(p.getUniqueId());
        if (ap != null) {
            ap.removeTag(PlayerTag.CHHUNT);
            ap.removeTag(PlayerTag.CH_CHICKEN);
            ap.removeTag(PlayerTag.CH_HUNTER);
            ap.removeScoreboardTag(PlayerTag.CHHUNT);
            ap.removeScoreboardTag(PlayerTag.CH_CHICKEN);
            ap.removeScoreboardTag(PlayerTag.CH_HUNTER);
        }
        p.removeScoreboardTag(PlayerTag.CHHUNT.tag());
        p.removeScoreboardTag(PlayerTag.CH_CHICKEN.tag());
        p.removeScoreboardTag(PlayerTag.CH_HUNTER.tag());

        p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.4f, 1.0f);
        p.sendMessage(Component.text()
                .append(Component.text("[", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text("Chicken Hunt", NamedTextColor.RED, TextDecoration.BOLD))
                .append(Component.text("]", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text(" Has abandonado Chicken Hunt.", NamedTextColor.RED))
                .build());
    }

    public void onSalvage(GameSession session, ArcadeManager mgr, Player p) {
        if (session == null || mgr == null || p == null) return;

        TeamUtils.clearPlayerTeams(p);
        p.getInventory().clear();
        p.getInventory().setArmorContents(new org.bukkit.inventory.ItemStack[4]);
        for (PotionEffect eff : p.getActivePotionEffects()) {
            p.removePotionEffect(eff.getType());
        }
        AttributeInstance mh = p.getAttribute(Attribute.MAX_HEALTH);
        if (mh != null) mh.setBaseValue(20.0);
        AttributeInstance js = p.getAttribute(resolveJumpStrengthAttribute());
        if (js != null) js.setBaseValue(0.7);
        AttributeInstance ms = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (ms != null) ms.setBaseValue(0.1);
        p.addPotionEffect(new PotionEffect(PotionEffectType.INSTANT_HEALTH, 1, 9, true, true, true));

        Location tp = mgr.arenas.chhuntChickenSpawn();
        tp = new Location(tp.getWorld(), -200, 108, -75, 180, 0);
        if (tp.getWorld() != null) p.teleportAsync(tp, PlayerTeleportEvent.TeleportCause.PLUGIN);

        ArcadePlayer ap = mgr.player(p.getUniqueId());
        if (ap != null) {
            ap.removeTag(PlayerTag.CHHUNT);
            ap.removeTag(PlayerTag.CH_CHICKEN);
            ap.removeTag(PlayerTag.CH_HUNTER);
            ap.removeTag(PlayerTag.CH_DISPLAY_HUNTER);
            ap.removeScoreboardTag(PlayerTag.CHHUNT);
            ap.removeScoreboardTag(PlayerTag.CH_CHICKEN);
            ap.removeScoreboardTag(PlayerTag.CH_HUNTER);
        }
        p.removeScoreboardTag(PlayerTag.CHHUNT.tag());
        p.removeScoreboardTag(PlayerTag.CH_CHICKEN.tag());
        p.removeScoreboardTag(PlayerTag.CH_HUNTER.tag());
    }

    // ===============================================================
    //  Death handlers — mirror datapack death_chicken / death_hunter.
    // ===============================================================

    void deathChicken(GameSession session, ArcadeManager mgr, UUID chickenId) {
        Player p = Bukkit.getPlayer(chickenId);
        if (p == null) return;
        if (!session.chickens.remove(chickenId)) return;

        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 0.5f, 1.0f);
        TeamUtils.clearPlayerTeams(p);
        ArcadePlayer ap = mgr.player(chickenId);
        if (ap != null) {
            ap.removeTag(PlayerTag.CHHUNT);
            ap.removeTag(PlayerTag.CH_CHICKEN);
            ap.removeScoreboardTag(PlayerTag.CHHUNT);
            ap.removeScoreboardTag(PlayerTag.CH_CHICKEN);
        }
        p.removeScoreboardTag(PlayerTag.CHHUNT.tag());
        p.removeScoreboardTag(PlayerTag.CH_CHICKEN.tag());
        p.getInventory().clear();
        p.getInventory().setArmorContents(new org.bukkit.inventory.ItemStack[4]);
        for (PotionEffect eff : p.getActivePotionEffects()) {
            p.removePotionEffect(eff.getType());
        }
        AttributeInstance js = p.getAttribute(resolveJumpStrengthAttribute());
        if (js != null) js.setBaseValue(0.7);
        AttributeInstance mh = p.getAttribute(Attribute.MAX_HEALTH);
        if (mh != null) mh.setBaseValue(20.0);

        Player killer = nearestHunter(p, mgr, 6.0);
        if (killer != null) {
            TeamUtils.join(killer, "ch_display_hunter");
            ArcadePlayer kap = mgr.player(killer.getUniqueId());
            if (kap != null) {
                kap.addTag(PlayerTag.CH_DISPLAY_HUNTER);
                kap.addScoreboardTag(PlayerTag.CH_DISPLAY_HUNTER);
            }
            mgr.plugin.getServer().sendMessage(deathChickenBanner(killer, p));
            TeamUtils.join(killer, "ch_hunter");
        }
        Location spawn = mgr.arenas.chhuntChickenSpawn();
        if (spawn.getWorld() != null) p.teleportAsync(spawn, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    void deathHunter(GameSession session, ArcadeManager mgr, UUID hunterId) {
        Player p = Bukkit.getPlayer(hunterId);
        if (p == null) return;
        if (!session.hunters.remove(hunterId)) return;

        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 0.5f, 1.0f);
        TeamUtils.clearPlayerTeams(p);
        ArcadePlayer ap = mgr.player(hunterId);
        if (ap != null) {
            ap.removeTag(PlayerTag.CHHUNT);
            ap.removeTag(PlayerTag.CH_HUNTER);
            ap.removeScoreboardTag(PlayerTag.CHHUNT);
            ap.removeScoreboardTag(PlayerTag.CH_HUNTER);
        }
        p.removeScoreboardTag(PlayerTag.CHHUNT.tag());
        p.removeScoreboardTag(PlayerTag.CH_HUNTER.tag());
        p.getInventory().clear();
        p.getInventory().setArmorContents(new org.bukkit.inventory.ItemStack[4]);
        for (PotionEffect eff : p.getActivePotionEffects()) {
            p.removePotionEffect(eff.getType());
        }
        AttributeInstance js = p.getAttribute(resolveJumpStrengthAttribute());
        if (js != null) js.setBaseValue(0.7);
        AttributeInstance mh = p.getAttribute(Attribute.MAX_HEALTH);
        if (mh != null) mh.setBaseValue(20.0);

        mgr.plugin.getServer().sendMessage(deathHunterBanner(p));

        Location spawn = mgr.arenas.chhuntChickenSpawn();
        if (spawn.getWorld() != null) p.teleportAsync(spawn, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    // ===============================================================
    //  Helpers
    // ===============================================================

    private static boolean anyAlive(java.util.Set<UUID> set) {
        if (set == null || set.isEmpty()) return false;
        for (UUID id : set) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && !p.isDead() && p.getHealth() > 0.0) return true;
        }
        return false;
    }

    private static Player nearestHunter(Player near, ArcadeManager mgr, double radius) {
        if (near == null || mgr == null) return null;
        Player best = null;
        double bestDistSq = radius * radius;
        for (java.util.Map.Entry<UUID, ArcadePlayer> e : mgr.players.entrySet()) {
            if (e.getValue() == null || !e.getValue().hasTag(PlayerTag.CH_HUNTER)) continue;
            Player h = Bukkit.getPlayer(e.getKey());
            if (h == null || h.getWorld() != near.getWorld()) continue;
            double d = h.getLocation().distanceSquared(near.getLocation());
            if (d <= bestDistSq) { bestDistSq = d; best = h; }
        }
        return best;
    }

    private static void scheduleCountdown(GameSession session, ArcadeManager mgr) {
        // Mirrors datapack start.mcfunction line 21: schedule countdown_5 100t after start.
        // We model that as a 100-tick delay before the first tick, then per-second ticks.
        mgr.scheduler.scheduler().runTaskLater(mgr.plugin, () -> {
            // 5 — green, 4 — yellow, 3 — gold, 2 — red, 1 — dark_red, 0 — "YA!".
            String[] labels = {"5", "4", "3", "2", "1", "YA!"};
            net.kyori.adventure.text.format.NamedTextColor[] colors = {
                    net.kyori.adventure.text.format.NamedTextColor.GREEN,
                    net.kyori.adventure.text.format.NamedTextColor.YELLOW,
                    net.kyori.adventure.text.format.NamedTextColor.GOLD,
                    net.kyori.adventure.text.format.NamedTextColor.RED,
                    net.kyori.adventure.text.format.NamedTextColor.DARK_RED,
                    net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE
            };
            for (int i = 0; i < labels.length; i++) {
                final String label = labels[i];
                final net.kyori.adventure.text.format.NamedTextColor color = colors[i];
                final long delay = 1L + i * 20L;
                final int idx = i;
                mgr.scheduler.scheduler().runTaskLater(mgr.plugin, () -> {
                    for (UUID id : session.players.keySet()) {
                        Player p = Bukkit.getPlayer(id);
                        if (p == null) continue;
                        TitleUtils.show(p,
                                Component.text(label, color, TextDecoration.BOLD)
                                        .decoration(TextDecoration.ITALIC, false),
                                Component.empty());
                        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f + idx * 0.2f);
                    }
                }, delay);
            }
            // After "YA!", reset movement_speed to vanilla, enable clock_on.
            long after = 1L + labels.length * 20L;
            mgr.scheduler.scheduler().runTaskLater(mgr.plugin, () -> {
                for (UUID id : session.players.keySet()) {
                    Player p = Bukkit.getPlayer(id);
                    if (p == null) continue;
                    AttributeInstance ms = p.getAttribute(Attribute.MOVEMENT_SPEED);
                    if (ms != null) ms.setBaseValue(0.1);
                }
                session.clockOn = true;
            }, after);
        }, 100L);
    }

    private static Attribute resolveJumpStrengthAttribute() {
        return Attribute.JUMP_STRENGTH;
    }

    private static Component winChickensBanner() {
        return Component.text()
                .append(Component.text("[", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text("Chicken Hunt", NamedTextColor.RED, TextDecoration.BOLD))
                .append(Component.text("]", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text(" \u00A1Los pollos han sobrevivido! ", NamedTextColor.GOLD))
                .build();
    }

    private static Component winHuntersBanner() {
        return Component.text()
                .append(Component.text("[", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text("Chicken Hunt", NamedTextColor.RED, TextDecoration.BOLD))
                .append(Component.text("]", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text(" \u00A1Los cazadores han acabado con todos los pollos! ", NamedTextColor.GOLD))
                .build();
    }

    private static Component deathChickenBanner(Player hunter, Player chicken) {
        return Component.text()
                .append(Component.text("[", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text("Chicken Hunt", NamedTextColor.RED, TextDecoration.BOLD))
                .append(Component.text("]", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text(" \u00A1", NamedTextColor.AQUA))
                .append(Component.text(hunter.getName(), NamedTextColor.DARK_PURPLE))
                .append(Component.text(" ha cazado a ", NamedTextColor.AQUA))
                .append(Component.text(chicken.getName(), NamedTextColor.RED))
                .append(Component.text("!", NamedTextColor.AQUA))
                .build();
    }

    private static Component deathHunterBanner(Player hunter) {
        return Component.text()
                .append(Component.text("[", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text("Chicken Hunt", NamedTextColor.RED, TextDecoration.BOLD))
                .append(Component.text("]", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD))
                .append(Component.text(" \u00A1", NamedTextColor.AQUA))
                .append(Component.text(hunter.getName(), NamedTextColor.DARK_PURPLE))
                .append(Component.text(" ha sido abatido!", NamedTextColor.AQUA))
                .build();
    }
}
