package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.Minigame;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameManager;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameState;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Admin sub-module for managing minigames.
 * <p>
 * Commands:
 * <ul>
 *   <li>/hs admin minigame pause &lt;player|all&gt; - Pause a minigame</li>
 *   <li>/hs admin minigame resume &lt;player|all&gt; - Resume a minigame</li>
 *   <li>/hs admin minigame cancel &lt;player|all&gt; - Cancel a minigame</li>
 *   <li>/hs admin minigame win &lt;player&gt; - Force win a minigame</li>
 *   <li>/hs admin minigame lose &lt;player&gt; - Force lose a minigame</li>
 *   <li>/hs admin minigame list - List all active minigames</li>
 * </ul>
 */
public class MinigameAdminSubModule implements SubModule {

    private static final String PERMISSION = HomelandSecurityPermission.ADMIN_TOOLS.getPermission();

    private final HomelandSecurity plugin;

    public MinigameAdminSubModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "minigame";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Pause, resume, cancel, force-end or list active minigames");
    }

    @Override
    public int getMinArgs() {
        return 1;
    }

    @Override
    public @NotNull String getPermission() {
        return PERMISSION;
    }

    private @NotNull MinigameManager getMinigameManager() {
        return plugin.getMinigameManager();
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        return switch (args.length) {
            case 1 -> Stream.of("pause", "resume", "cancel", "win", "lose", "list")
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .toList();
            case 2 -> {
                String action = args[0].toLowerCase();
                if (action.equals("list")) {
                    yield List.of();
                }
                // Include "all" for pause, resume, cancel
                List<String> options = action.equals("win") || action.equals("lose")
                        ? getPlayersInMinigames(args[1])
                        : Stream.concat(
                                Stream.of("all"),
                                getPlayersInMinigames(args[1]).stream()
                        ).toList();
                yield options;
            }
            default -> List.of();
        };
    }

    private @NotNull @Unmodifiable List<String> getPlayersInMinigames(String partial) {
        return getMinigameManager().getAllMinigames().stream()
                .filter(m -> m.getState() == MinigameState.RUNNING || m.getState() == MinigameState.PAUSED)
                .map(m -> m.getPlayer().getName())
                .filter(name -> name.toLowerCase().startsWith(partial.toLowerCase()))
                .toList();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return false;
        }

        String action = args[0].toLowerCase();
        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);

        return switch (action) {
            case "pause" -> handlePause(sender, subArgs);
            case "resume" -> handleResume(sender, subArgs);
            case "cancel" -> handleCancel(sender, subArgs);
            case "win" -> handleWin(sender, subArgs);
            case "lose" -> handleLose(sender, subArgs);
            case "list" -> handleList(sender);
            default -> {
                sender.sendMessage(Component.text("Unknown minigame action: " + action, NamedTextColor.RED));
                sendUsage(sender);
                yield false;
            }
        };
    }

    private boolean handlePause(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /hs admin minigame pause <player|all>", NamedTextColor.RED));
            return false;
        }

        String target = args[0];

        if (target.equalsIgnoreCase("all")) {
            getMinigameManager().pauseAll();
            sender.sendMessage(Component.text("All active minigames have been paused.", NamedTextColor.GREEN));
            return true;
        }

        return resolveAndExecute(sender, target, minigame -> {
            if (minigame.getState() != MinigameState.RUNNING) {
                sender.sendMessage(Component.text("Minigame is not running.", NamedTextColor.RED));
                return;
            }
            minigame.pause();
            sender.sendMessage(Component.text("Minigame paused for " + minigame.getPlayer().getName(), NamedTextColor.GREEN));
        });
    }

    private boolean handleResume(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /hs admin minigame resume <player|all>", NamedTextColor.RED));
            return false;
        }

        String target = args[0];

        if (target.equalsIgnoreCase("all")) {
            getMinigameManager().resumeAll();
            sender.sendMessage(Component.text("All paused minigames have been resumed.", NamedTextColor.GREEN));
            return true;
        }

        return resolveAndExecute(sender, target, minigame -> {
            if (minigame.getState() != MinigameState.PAUSED) {
                sender.sendMessage(Component.text("Minigame is not paused.", NamedTextColor.RED));
                return;
            }
            minigame.resume();
            sender.sendMessage(Component.text("Minigame resumed for " + minigame.getPlayer().getName(), NamedTextColor.GREEN));
        });
    }

    private boolean handleCancel(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /hs admin minigame cancel <player|all>", NamedTextColor.RED));
            return false;
        }

        String target = args[0];

        if (target.equalsIgnoreCase("all")) {
            getMinigameManager().cancelAll();
            sender.sendMessage(Component.text("All active minigames have been cancelled.", NamedTextColor.GREEN));
            return true;
        }

        return resolveAndExecute(sender, target, minigame -> {
            minigame.cancel();
            sender.sendMessage(Component.text("Minigame cancelled for " + minigame.getPlayer().getName(), NamedTextColor.GREEN));
        });
    }

    private boolean handleWin(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /hs admin minigame win <player>", NamedTextColor.RED));
            return false;
        }

        return resolveAndExecute(sender, args[0], minigame -> {
            minigame.forceWin();
            sender.sendMessage(Component.text("Force-won minigame for " + minigame.getPlayer().getName(), NamedTextColor.GREEN));
        });
    }

    private boolean handleLose(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /hs admin minigame lose <player>", NamedTextColor.RED));
            return false;
        }

        return resolveAndExecute(sender, args[0], minigame -> {
            minigame.forceLoss();
            sender.sendMessage(Component.text("Force-lost minigame for " + minigame.getPlayer().getName(), NamedTextColor.GREEN));
        });
    }

    private boolean handleList(@NotNull CommandSender sender) {
        var minigames = getMinigameManager().getAllMinigames();

        if (minigames.isEmpty()) {
            sender.sendMessage(Component.text("No active minigames.", NamedTextColor.GRAY));
            return true;
        }

        sender.sendMessage(Component.text("=== Active Minigames ===", NamedTextColor.GOLD));
        for (Minigame minigame : minigames) {
            String playerName = minigame.getPlayer().getName();
            String state = minigame.getState().name();
            int remaining = minigame.getRemainingTimeSeconds();
            String time = String.format("%02d:%02d", remaining / 60, remaining % 60);

            sender.sendMessage(Component.text()
                    .append(Component.text("- ", NamedTextColor.GRAY))
                    .append(Component.text(playerName, NamedTextColor.YELLOW))
                    .append(Component.text(" [" + state + "]", NamedTextColor.WHITE))
                    .append(Component.text(" Time: " + time, NamedTextColor.AQUA))
                    .build());
        }

        sender.sendMessage(Component.text("Total: " + minigames.size() + " minigame(s)", NamedTextColor.GRAY));
        return true;
    }

    private boolean resolveAndExecute(@NotNull CommandSender sender, @NotNull String target, @NotNull Consumer<Minigame> action) {
        // Try to resolve as UUID first
        try {
            UUID uuid = UUID.fromString(target);
            Minigame minigame = getMinigameManager().getMinigameByPlayer(uuid);
            if (minigame == null) {
                sender.sendMessage(Component.text("No active minigame found for that player.", NamedTextColor.RED));
                return false;
            }
            action.accept(minigame);
            return true;
        } catch (IllegalArgumentException ignored) {
            // Not a UUID, try as name
        }

        // Try online player
        Player onlinePlayer = Bukkit.getPlayerExact(target);
        if (onlinePlayer != null) {
            Minigame minigame = getMinigameManager().getMinigameByPlayer(onlinePlayer);
            if (minigame == null) {
                sender.sendMessage(Component.text("No active minigame found for " + target, NamedTextColor.RED));
                return false;
            }
            action.accept(minigame);
            return true;
        }

        // Use Mojang service for offline lookup
        plugin.getMojangService().getUUID(target).thenAccept(uuid -> {
            if (uuid == null) {
                sender.sendMessage(Component.text("Player not found: " + target, NamedTextColor.RED));
                return;
            }

            Minigame minigame = getMinigameManager().getMinigameByPlayer(uuid);
            if (minigame == null) {
                sender.sendMessage(Component.text("No active minigame found for " + target, NamedTextColor.RED));
                return;
            }

            // Execute on main thread
            plugin.getServer().getScheduler().runTask(plugin, () -> action.accept(minigame));
        });

        return true;
    }

    private void sendUsage(@NotNull CommandSender sender) {
        sender.sendMessage(Component.text("=== Minigame Admin Commands ===", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/hs admin minigame pause <player|all>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/hs admin minigame resume <player|all>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/hs admin minigame cancel <player|all>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/hs admin minigame win <player>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/hs admin minigame lose <player>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/hs admin minigame list", NamedTextColor.YELLOW));
    }
}
