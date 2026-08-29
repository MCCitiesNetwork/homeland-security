package net.democracycraft.homelandSecurity.internal.command.module;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.InvestigationListMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.MurderInvestigationMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Command module for viewing investigations.
 * <p>
 * Usage:
 * <ul>
 *   <li>/hs investigation - Opens the investigation list menu (players only)</li>
 *   <li>/hs investigation [title] - Opens the detail menu for a specific investigation</li>
 * </ul>
 * <p>
 * Permissions:
 * <ul>
 *   <li>homelandsecurity.investigation.list - View the investigation list</li>
 *   <li>homelandsecurity.investigation.view - View a specific investigation's details</li>
 * </ul>
 */
public class InvestigationCommandModule implements CommandModule {
    private final HomelandSecurity plugin;

    public InvestigationCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    private @NotNull InvestigationManager getInvestigationManager() {
        return plugin.getInvestigationManager();
    }

    @Override
    public @NotNull String getName() {
        return "investigation";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Browses investigations and views their details");
    }

    @Override
    public int getMinArgs() {
        return 0; // No args = list, with args = specific investigation
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of(HomelandSecurityPermission.INVESTIGATION_LIST.getPermission(), HomelandSecurityPermission.INVESTIGATION_VIEW.getPermission());
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!HomelandSecurityPermission.INVESTIGATION_VIEW.has(sender)) {
            return List.of();
        }

        // Return empty if manager is not ready yet
        if (!plugin.isInvestigationManagerReady()) {
            return List.of();
        }

        // Get all investigation titles as plain text
        Collection<Investigation<?, ?>> investigations = getInvestigationManager().getInvestigations();

        if(sender instanceof Player player){
            if(!HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(player)){
               investigations = getInvestigationManager().getInvestigations().stream()
                          .filter(inv -> inv.getStatus().isSearchable() && inv.isDetective(player.getUniqueId())) // can only see cases they have claimed
                          .toList();
            }
        }

        List<String> titles = investigations.stream()
                .map(inv -> PlainTextComponentSerializer
                        .plainText()
                        .serialize(
                                inv.getTitle()
                        )
                )
                .toList();

        // Join all args to support multi-word titles
        String currentInput = String.join(" ", args).toLowerCase();

        // Filter titles that start with the current input
        return titles.stream()
                .filter(title -> title
                        .toLowerCase()
                        .startsWith(currentInput)
                )
                .map(this::escapeForCompletion)
                .toList();
    }

    /**
     * Escapes a title for tab completion.
     * If the title contains spaces, wraps it in quotes.
     */
    @Contract(pure = true)
    private @NotNull String escapeForCompletion(@NotNull String title) {
        if (title.contains(" ")) {
            return "\"" + title + "\"";
        }
        return title;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender,
            @NotNull String @NotNull [] args
    ) {
        // Support: /hs investigation open <uuid>
        if (args.length > 0 && args[0].equalsIgnoreCase("open")) {
            return handleOpenById(sender, args);
        }

        // No arguments - show investigation list
        if (args.length == 0) {
            return handleListCommand(sender);
        }

        // With arguments - try to find and show a specific investigation by title
        return handleViewCommand(sender, args);
    }

    private boolean handleOpenById(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!HomelandSecurityPermission.INVESTIGATION_VIEW.has(sender)) {
            sender.sendMessage(Component.text("You don't have permission to view investigation details.", NamedTextColor.RED));
            return false;
        }

        if (!plugin.isInvestigationManagerReady()) {
            sender.sendMessage(Component.text("Investigations are still loading. Please wait...", NamedTextColor.YELLOW));
            return false;
        }

        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /hs investigation open <investigation-uuid>", NamedTextColor.YELLOW));
            return false;
        }

        String uuidString = args[1];
        try {
            UUID id = UUID.fromString(uuidString);
            Investigation<?, ?> investigation = getInvestigationManager().getInvestigation(id);
            if (investigation == null) {
                sender.sendMessage(Component.text("Investigation not found: " + uuidString, NamedTextColor.RED));
                return false;
            }

            // Player open the investigation detail menu based on type
            if (sender instanceof Player player) {
                // Same gate as the by-title path: the UUID leaks through chat links and
                // placeholders, so knowing it must not bypass the status/detective checks.
                if (!investigation.getStatus().isSearchable()) {
                    boolean isCaseDetective = investigation.isDetective(player.getUniqueId());
                    boolean hasOverride = HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(sender);

                    if (!isCaseDetective && !hasOverride) {
                        player.sendMessage(Component.text("Investigation is not in a viewable state: " + investigation.getStatus().name(), NamedTextColor.RED));
                        return false;
                    }
                    if (!isCaseDetective) {
                        player.sendMessage(Component.text("You are overriding the investigation status check", NamedTextColor.YELLOW));
                    }
                }

                if (investigation instanceof MurderInvestigation murderInvestigation) {
                    openMurderInvestigationMenu(player, murderInvestigation);
                } else {
                    player.sendMessage(Component.text("Unknown investigation type. Cannot display details.", NamedTextColor.RED));
                }
                return true;
            }

            sender.sendMessage(Component.text("Investigation: " + investigation.getTitle(), NamedTextColor.GOLD));
            sender.sendMessage(Component.text("UUID: " + investigation.getUniqueIdentifier(), NamedTextColor.WHITE));
            sender.sendMessage(Component.text("Status: " + investigation.getStatus().name(), NamedTextColor.YELLOW));
            return true;
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(Component.text("Invalid UUID: " + uuidString, NamedTextColor.RED));
            return false;
        }
    }

    private boolean handleListCommand(@NotNull CommandSender sender) {
        if (!HomelandSecurityPermission.INVESTIGATION_LIST.has(sender)) {
            sender.sendMessage(
                    Component.text(
                            "You don't have permission to view the investigation list.",
                            NamedTextColor.RED)
            );
            return false;
        }

        if (!plugin.isInvestigationManagerReady()) {
            sender.sendMessage(
                    Component.text(
                            "Investigations are still loading. Please wait...",
                            NamedTextColor.YELLOW)
            );
            return false;
        }

        if (sender instanceof ConsoleCommandSender) {
            // Console: list investigations in text format
            Collection<Investigation<?, ?>> investigations = getInvestigationManager().getInvestigations();

            if (investigations.isEmpty()) {
                sender.sendMessage(Component.text("No investigations found.", NamedTextColor.GRAY));
                return true;
            }

            sender.sendMessage(Component.text("=== Investigations ===", NamedTextColor.GOLD));
            for (Investigation<?, ?> inv : investigations) {
                String title = PlainTextComponentSerializer.plainText().serialize(inv.getTitle());
                String status = inv.getStatus().name();
                sender.sendMessage(Component.text()
                        .append(Component.text("- ", NamedTextColor.GRAY))
                        .append(Component.text(title, NamedTextColor.YELLOW))
                        .append(Component.text(" [" + status + "]", NamedTextColor.WHITE))
                        .build());
            }
            sender.sendMessage(Component.text("Total: " + investigations.size() + " investigation(s)", NamedTextColor.GRAY));
            return true;
        }

        // Player: open the investigation list menu
        if (!(sender instanceof Player player)) {
            return false;
        }

        InvestigationListMenuConfig listConfig = new InvestigationListMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getInvestigationListMenuConfig(),
                Map.of()
        );
        InvestigationListMenu listMenu = new InvestigationListMenu(plugin, getInvestigationManager(), listConfig, player);

        Dialog dialog = DialogFactory.create(listMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }

        return true;
    }

    private boolean handleViewCommand(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!HomelandSecurityPermission.INVESTIGATION_VIEW.has(sender)) {
            sender.sendMessage(Component.text("You don't have permission to view investigation details.", NamedTextColor.RED));
            return false;
        }

        if (!plugin.isInvestigationManagerReady()) {
            sender.sendMessage(Component.text("Investigations are still loading. Please wait...", NamedTextColor.YELLOW));
            return false;
        }

        // Join all args to get the full title (handles multi-word titles)
        String searchTitle = String.join(" ", args);

        // Remove surrounding quotes if present
        if (searchTitle.startsWith("\"") && searchTitle.endsWith("\"") && searchTitle.length() > 2) {
            searchTitle = searchTitle.substring(1, searchTitle.length() - 1);
        }

        // Find investigation by title (case-insensitive)
        final String finalSearchTitle = searchTitle.toLowerCase();
        Optional<Investigation<?, ?>> foundInvestigation = getInvestigationManager().getInvestigations().stream()
                .filter(inv -> {
                    String title = PlainTextComponentSerializer
                            .plainText()
                            .serialize(inv.getTitle()
                            );
                    return title.equalsIgnoreCase(finalSearchTitle);
                })
                .findFirst();

        if (foundInvestigation.isEmpty()) {
            // Try partial match
            foundInvestigation = getInvestigationManager().getInvestigations().stream()
                    .filter(inv -> {
                        String title = PlainTextComponentSerializer
                                .plainText()
                                .serialize(inv.getTitle()
                                );
                        return title.toLowerCase().contains(finalSearchTitle);
                    })
                    .findFirst();
        }

        if (foundInvestigation.isEmpty()) {
            sender.sendMessage(Component.text("Investigation not found: " + searchTitle, NamedTextColor.RED));
            return false;
        }

        Investigation<?, ?> investigation = foundInvestigation.get();
        String title = PlainTextComponentSerializer.plainText().serialize(investigation.getTitle());


        if (sender instanceof ConsoleCommandSender) {
            // Console show investigation details in text format
            sender.sendMessage(Component.text("Investigation: " + title, NamedTextColor.GOLD));
            sender.sendMessage(Component.text("UUID: " + investigation.getUniqueIdentifier(), NamedTextColor.WHITE));
            sender.sendMessage(Component.text("Status: " + investigation.getStatus().name(), NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Clues: " + investigation.getClues().size(), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("Suspects: " + investigation.getPerpetrators().size(), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("Victim: " + investigation.getVictim().getUniqueIdentifier(), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("Crime Location: " + investigation.getCrimeLocation().toVector(), NamedTextColor.GRAY));
            return true;
        }

        if (!(sender instanceof Player player)) {
            return false;
        }

        if(!investigation.getStatus().isSearchable()){
            boolean isCaseDetective = investigation.isDetective(player.getUniqueId());
            boolean hasOverride = HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(sender);

            if (!isCaseDetective && !hasOverride) {
                player.sendMessage(Component.text("Investigation is not in a viewable state: " + investigation.getStatus().name(), NamedTextColor.RED));
                return false;
            }
            if (!isCaseDetective) {
                player.sendMessage(Component.text("You are overriding the investigation status check", NamedTextColor.YELLOW));
            }
        }

        // Detect investigation type and open appropriate menu
        if (investigation instanceof MurderInvestigation murderInvestigation) {
            openMurderInvestigationMenu(player, murderInvestigation);
        } else {
            // For unknown types, show a message - in future add more menu types
            player.sendMessage(Component.text("Unknown investigation type. Cannot display details.", NamedTextColor.RED));
        }

        return true;
    }

    /**
     * Opens the MurderInvestigationDetailMenu, resolving victim name asynchronously via MojangService.
     */
    private void openMurderInvestigationMenu(@NotNull Player player, @NotNull MurderInvestigation investigation) {
        MojangService<HomelandSecurity> mojangService = plugin.getMojangService();
        UUID victimUuid = investigation.getVictim().getUniqueIdentifier();

        // Resolve victim name asynchronously
        mojangService.getName(victimUuid).thenAccept(victimName -> {
            // Run on main thread to show dialog
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                String title = PlainTextComponentSerializer.plainText().serialize(investigation.getTitle());
                FightDto fight = investigation.getFight();
                String resolvedVictimName = victimName != null ? victimName : victimUuid.toString().substring(0, 8);

                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("%investigation_title%", title);
                placeholders.put("%investigation_status%", investigation.getStatus().name());
                placeholders.put("%clue_count%", String.valueOf(investigation.getClues().size()));
                placeholders.put("%suspect_count%", String.valueOf(investigation.getPerpetrators().size()));
                placeholders.put("%victim_name%", resolvedVictimName);
                placeholders.put("%death_cause%", investigation.getVictim().getDeathCause().name());
                placeholders.put("%fight_id%", fight.getFightUniqueIdentifier().toString().substring(0, 8));
                placeholders.put("%attack_count%", String.valueOf(fight.getAttacks().size()));
                placeholders.put("%self_defence%", String.valueOf(investigation.isSelfDefence()));

                MurderInvestigationMenu menu = getMurderInvestigationMenuWithName(investigation, placeholders, resolvedVictimName, player);

                Dialog dialog = DialogFactory.create(menu);
                if (dialog != null) {
                    player.showDialog(dialog);
                }
            });
        }).exceptionally(ex -> {
            StyledLog.warn(plugin.getComponentLogger(), "Investigations", "Failed to resolve victim name for " + victimUuid + ": " + ex.getMessage());
            // Fallback: use UUID
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                String title = PlainTextComponentSerializer.plainText().serialize(investigation.getTitle());
                Map<String, String> placeholders = extractPlaceHolders(investigation, title, victimUuid);

                MurderInvestigationMenu menu = getMurderInvestigationMenuWithUniqueIdentifier(investigation, victimUuid, placeholders, player);

                Dialog dialog = DialogFactory.create(menu);
                if (dialog != null) {
                    player.showDialog(dialog);
                }
            });
            return null;
        });
    }

    private @NotNull MurderInvestigationMenu getMurderInvestigationMenuWithName(
            @NotNull MurderInvestigation investigation,
            @NotNull Map<String, String> placeholders,
            @NotNull String resolvedVictimName,
            @NotNull Player player
    )
    {
        placeholders.put("%victim_name%", resolvedVictimName);

        MurderInvestigationMenuConfig config = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );

        return new MurderInvestigationMenu(
                plugin,
                investigation,
                config,
                getInvestigationManager(),
                resolvedVictimName,
                player
        );
    }

    private @NotNull MurderInvestigationMenu getMurderInvestigationMenuWithUniqueIdentifier(
            @NotNull MurderInvestigation investigation,
            @NotNull UUID victimUuid,
            @NotNull Map<String, String> placeholders,
            @NotNull Player player
    ) {
        String fallbackVictimName = victimUuid.toString().substring(0, 8);
        placeholders.put("%victim_name%", fallbackVictimName);
        MurderInvestigationMenuConfig config = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );

        return new MurderInvestigationMenu(
                plugin,
                investigation,
                config,
                getInvestigationManager(),
                fallbackVictimName,
                player
        );
    }

    private static @NotNull Map<String, String> extractPlaceHolders(
            @NotNull MurderInvestigation investigation,
            @NotNull String title,
            @NotNull UUID victimUuid
    ) {
        FightDto fight = investigation.getFight();

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%investigation_title%", title);
        placeholders.put("%investigation_status%", investigation.getStatus().name());
        placeholders.put("%clue_count%", String.valueOf(investigation.getClues().size()));
        placeholders.put("%suspect_count%", String.valueOf(investigation.getPerpetrators().size()));
        placeholders.put("%victim_name%", victimUuid.toString().substring(0, 8));
        placeholders.put("%death_cause%", investigation.getVictim().getDeathCause().name());
        placeholders.put("%fight_id%", fight.getFightUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%attack_count%", String.valueOf(fight.getAttacks().size()));
        placeholders.put("%self_defence%", String.valueOf(investigation.isSelfDefence()));
        return placeholders;
    }
}
