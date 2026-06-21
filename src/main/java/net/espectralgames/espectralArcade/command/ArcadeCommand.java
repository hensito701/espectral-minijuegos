package net.espectralgames.espectralArcade.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.espectralgames.espectralArcade.EspectralArcade;
import net.espectralgames.espectralArcade.api.ArcadeGame;
import net.espectralgames.espectralArcade.game.sign.ArcadeSignPlacer;
import net.espectralgames.espectralArcade.game.sign.SignType;
import net.espectralgames.espectralArcade.lobby.LobbyBookBuilder;
import net.espectralgames.espectralArcade.manager.ArcadeManager;
import net.espectralgames.espectralArcade.util.MiniMessageBuilder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Top-level {@code /arcade} command. Brigadier-built, mirrors UHC's
 * {@code UhcCommand.builder()} shape: a single root literal with one
 * {@code .then(...)} per subcommand, each gated by {@code arcade.host}.
 *
 * <p>Subcommands: {@code book | start <ns> | stop <ns> | rejoin | salvage |
 * reload | linkhand <ns> <join|leave> | status}.
 */
public final class ArcadeCommand {

    public static final String PERM_HOST = "arcade.host";

    private final EspectralArcade plugin;

    public ArcadeCommand() {
        this.plugin = EspectralArcade.getPlugin();
    }

    public LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("arcade")
                .then(Commands.literal("book")
                        .executes(this::runBook))
                .then(Commands.literal("start")
                        .requires(src -> src.getSender().hasPermission(PERM_HOST))
                        .then(Commands.argument("namespace", StringArgumentType.word())
                                .suggests((ctx, sb) -> {
                                    for (ArcadeGame g : ArcadeGame.values()) {
                                        if (g == ArcadeGame.LOBBY) continue;
                                        sb.suggest(g.namespace());
                                    }
                                    return sb.buildFuture();
                                })
                                .executes(this::runStart)))
                .then(Commands.literal("stop")
                        .requires(src -> src.getSender().hasPermission(PERM_HOST))
                        .then(Commands.argument("namespace", StringArgumentType.word())
                                .suggests((ctx, sb) -> {
                                    for (ArcadeGame g : ArcadeGame.values()) {
                                        if (g == ArcadeGame.LOBBY) continue;
                                        sb.suggest(g.namespace());
                                    }
                                    return sb.buildFuture();
                                })
                                .executes(this::runStop)))
                .then(Commands.literal("rejoin")
                        .executes(this::runRejoin))
                .then(Commands.literal("salvage")
                        .requires(src -> src.getSender().hasPermission(PERM_HOST))
                        .executes(this::runSalvage))
                .then(Commands.literal("reload")
                        .requires(src -> src.getSender().hasPermission(PERM_HOST))
                        .executes(this::runReload))
                .then(Commands.literal("linkhand")
                        .requires(src -> src.getSender().hasPermission(PERM_HOST))
                        .then(Commands.argument("namespace", StringArgumentType.word())
                                .suggests((ctx, sb) -> {
                                    for (ArcadeGame g : ArcadeGame.values()) {
                                        if (g == ArcadeGame.LOBBY) continue;
                                        sb.suggest(g.namespace());
                                    }
                                    return sb.buildFuture();
                                })
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .suggests((ctx, sb) -> {
                                            sb.suggest("join");
                                            sb.suggest("leave");
                                            return sb.buildFuture();
                                        })
                                        .executes(this::runLinkhand))))
                .then(Commands.literal("status")
                        .requires(src -> src.getSender().hasPermission(PERM_HOST))
                        .executes(this::runStatus))
                .build();
    }

    // ---------------------------------------------------------------
    //  Subcommand handlers
    // ---------------------------------------------------------------

    private int runBook(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(sender instanceof Player p)) {
            sender.sendMessage(Component.text("This command requires a player.", NamedTextColor.RED));
            return 0;
        }
        LobbyBookBuilder.give(p, plugin);
        p.sendMessage(MiniMessageBuilder.minimessage(
                "<dark_gray>[<aqua>Arcade<dark_gray>] <gray>➤ <white>Libro entregado."));
        return Command.SINGLE_SUCCESS;
    }

    private int runStart(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String ns = ctx.getArgument("namespace", String.class);
        ArcadeGame g = ArcadeGame.fromNamespace(ns);
        if (g == null) {
            sender.sendMessage(Component.text("Unknown namespace: " + ns, NamedTextColor.RED));
            return 0;
        }
        ArcadeManager mgr = plugin.getManager();
        Player host = sender instanceof Player p ? p : null;
        boolean ok = mgr.forceStart(g, host);
        sender.sendMessage(MiniMessageBuilder.minimessage(
                "<dark_gray>[<aqua>Arcade<dark_gray>] <gray>➤ "
                        + (ok ? "<green>Inicio forzado: " : "<red>No se pudo iniciar: ")
                        + "<white>" + g.displayName()));
        return ok ? Command.SINGLE_SUCCESS : 0;
    }

    private int runStop(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String ns = ctx.getArgument("namespace", String.class);
        ArcadeGame g = ArcadeGame.fromNamespace(ns);
        if (g == null) {
            sender.sendMessage(Component.text("Unknown namespace: " + ns, NamedTextColor.RED));
            return 0;
        }
        boolean ok = plugin.getManager().forceStop(g);
        sender.sendMessage(MiniMessageBuilder.minimessage(
                "<dark_gray>[<aqua>Arcade<dark_gray>] <gray>➤ "
                        + (ok ? "<green>Detenido: " : "<red>No se pudo detener: ")
                        + "<white>" + g.displayName()));
        return ok ? Command.SINGLE_SUCCESS : 0;
    }

    private int runRejoin(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(sender instanceof Player p)) {
            sender.sendMessage(Component.text("This command requires a player.", NamedTextColor.RED));
            return 0;
        }
        boolean ok = plugin.getManager().rejoin(p);
        p.sendMessage(MiniMessageBuilder.minimessage(
                "<dark_gray>[<aqua>Arcade<dark_gray>] <gray>➤ "
                        + (ok ? "<green>Re-unido al juego." : "<yellow>No estás en ningún juego.")));
        return Command.SINGLE_SUCCESS;
    }

    private int runSalvage(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        int n = plugin.getManager().salvageAll();
        sender.sendMessage(MiniMessageBuilder.minimessage(
                "<dark_gray>[<aqua>Arcade<dark_gray>] <gray>➤ <white>Jugadores recuperados: <aqua>" + n));
        return Command.SINGLE_SUCCESS;
    }

    private int runReload(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        plugin.reloadConfigs();
        sender.sendMessage(MiniMessageBuilder.minimessage(
                "<dark_gray>[<aqua>Arcade<dark_gray>] <gray>➤ <green>Configs recargadas."));
        return Command.SINGLE_SUCCESS;
    }

    private int runLinkhand(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(sender instanceof Player p)) {
            sender.sendMessage(Component.text("This command requires a player.", NamedTextColor.RED));
            return 0;
        }
        String ns = ctx.getArgument("namespace", String.class);
        String typeRaw = ctx.getArgument("type", String.class);
        ArcadeGame g = ArcadeGame.fromNamespace(ns);
        SignType t;
        try {
            t = SignType.valueOf(typeRaw.toUpperCase());
        } catch (IllegalArgumentException ex) {
            p.sendMessage(Component.text("Type must be 'join' or 'leave'.", NamedTextColor.RED));
            return 0;
        }
        if (g == null) {
            p.sendMessage(Component.text("Unknown namespace: " + ns, NamedTextColor.RED));
            return 0;
        }
        ArcadeSignPlacer.startLink(p, g, t);
        return Command.SINGLE_SUCCESS;
    }

    private int runStatus(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(sender instanceof Player p)) {
            sender.sendMessage(Component.text("This command requires a player.", NamedTextColor.RED));
            return 0;
        }
        plugin.getManager().dumpState(p);
        return Command.SINGLE_SUCCESS;
    }
}
