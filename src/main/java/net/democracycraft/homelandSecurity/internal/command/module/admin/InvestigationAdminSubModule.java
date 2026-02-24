package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.police.DetectiveRoleImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Admin sub-module for managing investigations.
 * <p>
 * Commands:
 * <ul>
 *   <li>/hs admin investigation progress &lt;title&gt; &lt;player&gt; &lt;add|remove|set&gt; &lt;amount&gt;</li>
 *   <li>/hs admin investigation detective &lt;title&gt; &lt;add|remove&gt; &lt;player&gt;</li>
 * </ul>
 */
public class InvestigationAdminSubModule implements SubModule {

    private static final String PERMISSION = "democracycrime.admin.tools";

    private final HomelandSecurity plugin;

    public InvestigationAdminSubModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "investigation";
    }

    @Override
    public int getMinArgs() {
        return 1; // At least the action (progress/detective)
    }

    @Override
    public @NotNull String getPermission() {
        return PERMISSION;
    }

    private InvestigationManager getInvestigationManager() {
        return plugin.getInvestigationManager();
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!plugin.isInvestigationManagerReady()) return List.of();

        return switch (args.length) {
            case 1 -> Stream.of("progress", "detective")
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .toList();
            case 2 -> getInvestigationTitleCompletions(args[1]);
            case 3 -> getThirdArgCompletions(args[0], args[2]);
            case 4 -> getFourthArgCompletions(args[0], args[3]);
            default -> List.of();
        };
    }

    private List<String> getInvestigationTitleCompletions(String partial) {
        return getInvestigationManager().getInvestigations().stream()
                .map(inv -> PlainTextComponentSerializer.plainText().serialize(inv.getTitle()))
                .filter(title -> title.toLowerCase().startsWith(partial.toLowerCase()))
                .map(this::escapeTitle)
                .toList();
    }

    private List<String> getThirdArgCompletions(String action, String partial) {
        if (action.equalsIgnoreCase("progress")) {
            // Player name completion
            return getOnlinePlayerNames(partial);
        } else if (action.equalsIgnoreCase("detective")) {
            return Stream.of("add", "remove")
                    .filter(s -> s.startsWith(partial.toLowerCase()))
                    .toList();
        }
        return List.of();
    }

    private List<String> getFourthArgCompletions(String action, String partial) {
        if (action.equalsIgnoreCase("progress")) {
            return Stream.of("add", "remove", "set")
                    .filter(s -> s.startsWith(partial.toLowerCase()))
                    .toList();
        } else if (action.equalsIgnoreCase("detective")) {
            // Player name completion
            return getOnlinePlayerNames(partial);
        }
        return List.of();
    }

    private List<String> getOnlinePlayerNames(String partial) {
        return Bukkit.getOnlinePlayers().stream()
                .map(p -> p.getName())
                .filter(name -> name.toLowerCase().startsWith(partial.toLowerCase()))
                .toList();
    }

    private String escapeTitle(String title) {
        return title.contains(" ") ? "\"" + title + "\"" : title;
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!plugin.isInvestigationManagerReady()) {
            sender.sendMessage(Component.text("Investigations are still loading. Please wait...", NamedTextColor.YELLOW));
            return false;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return false;
        }

        String action = args[0].toLowerCase();
        return switch (action) {
            case "progress" -> handleProgress(sender, Arrays.copyOfRange(args, 1, args.length));
            case "detective" -> handleDetective(sender, Arrays.copyOfRange(args, 1, args.length));
            default -> {
                sender.sendMessage(Component.text("Unknown action: " + action, NamedTextColor.RED));
                sendUsage(sender);
                yield false;
            }
        };
    }

    // ==================== Progress Command ====================
    // /hs admin investigation progress <title> <player> <add|remove|set> <amount>

    private boolean handleProgress(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length < 4) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation progress <title> <player> <add|remove|set> <amount>", NamedTextColor.RED));
            return false;
        }

        String title = parseTitle(args, 0);
        int titleEndIndex = getTitleEndIndex(args, 0);

        if (args.length < titleEndIndex + 4) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation progress <title> <player> <add|remove|set> <amount>", NamedTextColor.RED));
            return false;
        }

        String playerArg = args[titleEndIndex + 1];
        String operation = args[titleEndIndex + 2];
        String amountStr = args[titleEndIndex + 3];

        Investigation<?, ?> investigation = findInvestigation(title);
        if (investigation == null) {
            sender.sendMessage(Component.text("Investigation not found: " + title, NamedTextColor.RED));
            return false;
        }

        int amount;
        try {
            amount = Integer.parseInt(amountStr);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Invalid amount: " + amountStr, NamedTextColor.RED));
            return false;
        }

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                sender.sendMessage(Component.text("Player not found: " + playerArg, NamedTextColor.RED));
                return;
            }

            if (!investigation.isDetective(uuid)) {
                sender.sendMessage(Component.text("Player is not a detective on this investigation.", NamedTextColor.RED));
                return;
            }

            int currentProgress = investigation.getDetectiveProgress(uuid);
            int newProgress = switch (operation.toLowerCase()) {
                case "add" -> currentProgress + amount;
                case "remove" -> Math.max(0, currentProgress - amount);
                case "set" -> amount;
                default -> {
                    sender.sendMessage(Component.text("Invalid operation: " + operation + ". Use add, remove, or set.", NamedTextColor.RED));
                    yield -1;
                }
            };

            if (newProgress < 0) return;

            investigation.setDetectiveProgress(uuid, newProgress);
            getInvestigationManager().saveInDatabase(investigation);

            sender.sendMessage(Component.text("Progress updated: " + currentProgress + " -> " + newProgress, NamedTextColor.GREEN));
        });

        return true;
    }

    // ==================== Detective Command ====================
    // /hs admin investigation detective <title> <add|remove> <player>

    private boolean handleDetective(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation detective <title> <add|remove> <player>", NamedTextColor.RED));
            return false;
        }

        String title = parseTitle(args, 0);
        int titleEndIndex = getTitleEndIndex(args, 0);

        if (args.length < titleEndIndex + 3) {
            sender.sendMessage(Component.text("Usage: /hs admin investigation detective <title> <add|remove> <player>", NamedTextColor.RED));
            return false;
        }

        String operation = args[titleEndIndex + 1];
        String playerArg = args[titleEndIndex + 2];

        Investigation<?, ?> investigation = findInvestigation(title);
        if (investigation == null) {
            sender.sendMessage(Component.text("Investigation not found: " + title, NamedTextColor.RED));
            return false;
        }

        resolvePlayerUuid(playerArg).thenAccept(uuid -> {
            if (uuid == null) {
                sender.sendMessage(Component.text("Player not found: " + playerArg, NamedTextColor.RED));
                return;
            }

            switch (operation.toLowerCase()) {
                case "add" -> {
                    if (investigation.isDetective(uuid)) {
                        sender.sendMessage(Component.text("Player is already a detective on this investigation.", NamedTextColor.YELLOW));
                        return;
                    }
                    PoliceRole detective = new DetectiveRoleImp(uuid, 0);
                    investigation.assignDetective(detective);
                    getInvestigationManager().saveInDatabase(investigation);
                    sender.sendMessage(Component.text("Detective added to investigation.", NamedTextColor.GREEN));
                }
                case "remove" -> {
                    if (!investigation.isDetective(uuid)) {
                        sender.sendMessage(Component.text("Player is not a detective on this investigation.", NamedTextColor.YELLOW));
                        return;
                    }
                    investigation.removeDetective(uuid);
                    getInvestigationManager().saveInDatabase(investigation);
                    sender.sendMessage(Component.text("Detective removed from investigation.", NamedTextColor.GREEN));
                }
                default -> sender.sendMessage(Component.text("Invalid operation: " + operation + ". Use add or remove.", NamedTextColor.RED));
            }
        });

        return true;
    }

    // ==================== Helper Methods ====================

    private @Nullable Investigation<?, ?> findInvestigation(@NotNull String title) {
        String searchTitle = title.toLowerCase();
        return getInvestigationManager().getInvestigations().stream()
                .filter(inv -> {
                    String invTitle = PlainTextComponentSerializer.plainText().serialize(inv.getTitle());
                    return invTitle.equalsIgnoreCase(searchTitle) || invTitle.toLowerCase().contains(searchTitle);
                })
                .findFirst()
                .orElse(null);
    }

    private CompletableFuture<UUID> resolvePlayerUuid(@NotNull String playerArg) {
        // Try to parse as UUID first
        try {
            UUID uuid = UUID.fromString(playerArg);
            return CompletableFuture.completedFuture(uuid);
        } catch (IllegalArgumentException ignored) {
            // Not a UUID, try as player name
        }

        // Try online player first
        var onlinePlayer = Bukkit.getPlayerExact(playerArg);
        if (onlinePlayer != null) {
            return CompletableFuture.completedFuture(onlinePlayer.getUniqueId());
        }

        // Try offline player (cached by Bukkit)
        @SuppressWarnings("deprecation")
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerArg);
        if (offlinePlayer.hasPlayedBefore() || offlinePlayer.isOnline()) {
            return CompletableFuture.completedFuture(offlinePlayer.getUniqueId());
        }

        // Player never joined this server - return null
        // Note: Could integrate with external API in the future if needed
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Parses a title that may be quoted or unquoted.
     */
    private String parseTitle(String[] args, int startIndex) {
        if (startIndex >= args.length) return "";

        String first = args[startIndex];
        if (first.startsWith("\"")) {
            StringBuilder sb = new StringBuilder();
            for (int i = startIndex; i < args.length; i++) {
                if (sb.length() > 0) sb.append(" ");
                sb.append(args[i]);
                if (args[i].endsWith("\"")) break;
            }
            String result = sb.toString();
            // Remove surrounding quotes
            if (result.startsWith("\"") && result.endsWith("\"") && result.length() > 2) {
                return result.substring(1, result.length() - 1);
            }
            return result;
        }
        return first;
    }

    /**
     * Gets the index of the last argument that is part of the title.
     */
    private int getTitleEndIndex(String[] args, int startIndex) {
        if (startIndex >= args.length) return startIndex;

        String first = args[startIndex];
        if (first.startsWith("\"")) {
            for (int i = startIndex; i < args.length; i++) {
                if (args[i].endsWith("\"")) return i;
            }
        }
        return startIndex;
    }

    private void sendUsage(@NotNull CommandSender sender) {
        sender.sendMessage(Component.text("=== Investigation Admin Commands ===", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/hs admin investigation progress <title> <player> <add|remove|set> <amount>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/hs admin investigation detective <title> <add|remove> <player>", NamedTextColor.YELLOW));
    }
}
