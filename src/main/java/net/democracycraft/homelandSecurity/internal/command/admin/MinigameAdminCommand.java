package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.Minigame;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameManager;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameState;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * {@code /hs admin minigame ...} - reaches into a minigame someone is mid-way through: pause it,
 * resume it, cancel it, force it to end either way, or list what is running.
 * <p>
 * {@code pause}, {@code resume} and {@code cancel} take {@code all} as well as a player, because
 * they are the three that make sense server-wide; {@code win} and {@code lose} decide one player's
 * session and never took it. That split was a string compare in the old completion code and a
 * second one in the handler - here each verb is its own node, so the argument that completes is the
 * argument that runs.
 */
public record MinigameAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    /** The gate the parent {@code /hs admin} node carried, and this sub-module's own permission. */
    private static final String ADMIN_TOOLS = HomelandSecurityPermission.ADMIN_TOOLS.getPermission();

    private static final String ALL = "all";

    public MinigameAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> base = builder
                .literal("admin")
                .literal("minigame")
                .permission(ADMIN_TOOLS);

        return List.of(
                pause(base),
                resume(base),
                cancel(base),
                win(base),
                lose(base),
                list(base));
    }

    private @NotNull Command<Source> pause(@NotNull Command.Builder<Source> base) {
        return targeted(base, "pause", true)
                .commandDescription(Description.of("Pauses a running minigame, or every one of them"))
                .handler(context -> {
                    CommandSender sender = context.sender().source();
                    String target = context.get("target");

                    if (target.equalsIgnoreCase(ALL)) {
                        minigameManager().pauseAll();
                        Messages.send(sender, MessageKeys.ADMIN_MG_ALL_PAUSED);
                        return;
                    }

                    resolveAndExecute(sender, target, minigame -> {
                        if (minigame.getState() != MinigameState.RUNNING) {
                            Messages.send(sender, MessageKeys.ADMIN_MG_NOT_RUNNING);
                            return;
                        }
                        minigame.pause();
                        Messages.send(sender, MessageKeys.ADMIN_MG_PAUSED_FOR,
                                Messages.value("player", minigame.getPlayer().getName()));
                    });
                })
                .build();
    }

    private @NotNull Command<Source> resume(@NotNull Command.Builder<Source> base) {
        return targeted(base, "resume", true)
                .commandDescription(Description.of("Resumes a paused minigame, or every one of them"))
                .handler(context -> {
                    CommandSender sender = context.sender().source();
                    String target = context.get("target");

                    if (target.equalsIgnoreCase(ALL)) {
                        minigameManager().resumeAll();
                        Messages.send(sender, MessageKeys.ADMIN_MG_ALL_RESUMED);
                        return;
                    }

                    resolveAndExecute(sender, target, minigame -> {
                        if (minigame.getState() != MinigameState.PAUSED) {
                            Messages.send(sender, MessageKeys.ADMIN_MG_NOT_PAUSED);
                            return;
                        }
                        minigame.resume();
                        Messages.send(sender, MessageKeys.ADMIN_MG_RESUMED_FOR,
                                Messages.value("player", minigame.getPlayer().getName()));
                    });
                })
                .build();
    }

    private @NotNull Command<Source> cancel(@NotNull Command.Builder<Source> base) {
        return targeted(base, "cancel", true)
                .commandDescription(Description.of("Cancels a minigame, or every one of them"))
                .handler(context -> {
                    CommandSender sender = context.sender().source();
                    String target = context.get("target");

                    if (target.equalsIgnoreCase(ALL)) {
                        minigameManager().cancelAll();
                        Messages.send(sender, MessageKeys.ADMIN_MG_ALL_CANCELLED);
                        return;
                    }

                    resolveAndExecute(sender, target, minigame -> {
                        minigame.cancel();
                        Messages.send(sender, MessageKeys.ADMIN_MG_CANCELLED_FOR,
                                Messages.value("player", minigame.getPlayer().getName()));
                    });
                })
                .build();
    }

    private @NotNull Command<Source> win(@NotNull Command.Builder<Source> base) {
        return targeted(base, "win", false)
                .commandDescription(Description.of("Ends a player's minigame as a win"))
                .handler(context -> {
                    CommandSender sender = context.sender().source();
                    resolveAndExecute(sender, context.get("target"), minigame -> {
                        minigame.forceWin();
                        Messages.send(sender, MessageKeys.ADMIN_MG_FORCE_WON_FOR,
                                Messages.value("player", minigame.getPlayer().getName()));
                    });
                })
                .build();
    }

    private @NotNull Command<Source> lose(@NotNull Command.Builder<Source> base) {
        return targeted(base, "lose", false)
                .commandDescription(Description.of("Ends a player's minigame as a loss"))
                .handler(context -> {
                    CommandSender sender = context.sender().source();
                    resolveAndExecute(sender, context.get("target"), minigame -> {
                        minigame.forceLoss();
                        Messages.send(sender, MessageKeys.ADMIN_MG_FORCE_LOST_FOR,
                                Messages.value("player", minigame.getPlayer().getName()));
                    });
                })
                .build();
    }

    private @NotNull Command<Source> list(@NotNull Command.Builder<Source> base) {
        return base
                .literal("list")
                .commandDescription(Description.of("Lists every active minigame"))
                .handler(this::executeList)
                .build();
    }

    private void executeList(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        var minigames = minigameManager().getAllMinigames();

        if (minigames.isEmpty()) {
            Messages.send(sender, MessageKeys.ADMIN_MG_NONE_ACTIVE);
            return;
        }

        Messages.send(sender, MessageKeys.ADMIN_MG_LIST_HEADER);
        for (Minigame minigame : minigames) {
            String playerName = minigame.getPlayer().getName();
            String state = minigame.getState().name();
            int remaining = minigame.getRemainingTimeSeconds();
            String time = String.format("%02d:%02d", remaining / 60, remaining % 60);

            Messages.send(sender, MessageKeys.ADMIN_MG_LIST_ENTRY,
                    Messages.value("player", playerName),
                    Messages.value("state", state),
                    Messages.value("time", time));
        }

        Messages.send(sender, MessageKeys.ADMIN_MG_LIST_TOTAL, Messages.value("total", String.valueOf(minigames.size())));
    }

    // Helpers

    /**
     * A verb and the player it acts on. The target stays a plain string because the resolver behind
     * it accepts a UUID and an offline name through Mojang, neither of which Cloud's player parsers
     * reach - and {@code all} is not a player at all.
     */
    private @NotNull Command.Builder<Source> targeted(
            @NotNull Command.Builder<Source> base,
            @NotNull String verb,
            boolean acceptsAll) {
        return base
                .literal(verb)
                .required("target", StringParser.stringParser(), minigameTargets(acceptsAll));
    }

    private @NotNull SuggestionProvider<Source> minigameTargets(boolean acceptsAll) {
        return SuggestionProvider.blockingStrings((context, input) -> {
            String partial = input.peekString().toLowerCase(Locale.ROOT);

            List<String> options = new ArrayList<>();
            if (acceptsAll && ALL.startsWith(partial)) {
                options.add(ALL);
            }
            // Only a live session can be acted on, so only its player is worth offering.
            for (Minigame minigame : minigameManager().getAllMinigames()) {
                if (minigame.getState() != MinigameState.RUNNING && minigame.getState() != MinigameState.PAUSED) {
                    continue;
                }
                String name = minigame.getPlayer().getName();
                if (name.toLowerCase(Locale.ROOT).startsWith(partial)) {
                    options.add(name);
                }
            }
            return options;
        });
    }

    private void resolveAndExecute(@NotNull CommandSender sender, @NotNull String target, @NotNull Consumer<Minigame> action) {
        // Try to resolve as UUID first
        try {
            UUID uuid = UUID.fromString(target);
            Minigame minigame = minigameManager().getMinigameByPlayer(uuid);
            if (minigame == null) {
                Messages.send(sender, MessageKeys.ADMIN_MG_NONE_FOR_THAT_PLAYER);
                return;
            }
            action.accept(minigame);
            return;
        } catch (IllegalArgumentException ignored) {
            // Not a UUID, try as name
        }

        // Try online player
        Player onlinePlayer = Bukkit.getPlayerExact(target);
        if (onlinePlayer != null) {
            Minigame minigame = minigameManager().getMinigameByPlayer(onlinePlayer);
            if (minigame == null) {
                Messages.send(sender, MessageKeys.ADMIN_MG_NONE_FOR_PLAYER, Messages.value("player", target));
                return;
            }
            action.accept(minigame);
            return;
        }

        // Use Mojang service for offline lookup
        plugin.getMojangService().getUUID(target).thenAccept(uuid -> {
            if (uuid == null) {
                Messages.send(sender, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", target));
                return;
            }

            Minigame minigame = minigameManager().getMinigameByPlayer(uuid);
            if (minigame == null) {
                Messages.send(sender, MessageKeys.ADMIN_MG_NONE_FOR_PLAYER, Messages.value("player", target));
                return;
            }

            // Execute on main thread
            plugin.getServer().getScheduler().runTask(plugin, () -> action.accept(minigame));
        });
    }

    private @NotNull MinigameManager minigameManager() {
        return plugin.getMinigameManager();
    }
}
