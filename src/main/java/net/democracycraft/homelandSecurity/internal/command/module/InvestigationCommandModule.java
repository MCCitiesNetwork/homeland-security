package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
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

    private static final String PERMISSION_LIST = "homelandsecurity.investigation.list";
    private static final String PERMISSION_VIEW = "homelandsecurity.investigation.view";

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
    public int getMinArgs() {
        return 0; // No args = list, with args = specific investigation
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of(PERMISSION_LIST, PERMISSION_VIEW);
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission(PERMISSION_VIEW)) {
            return List.of();
        }

        // Return empty if manager is not ready yet
        if (!plugin.isInvestigationManagerReady()) {
            return List.of();
        }

        // Get all investigation titles as plain text
        Collection<Investigation<?, ?>> investigations = getInvestigationManager().getInvestigations();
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
        // No arguments - show investigation list
        if (args.length == 0) {
            return handleListCommand(sender);
        }

        // With arguments - try to find and show a specific investigation
        return handleViewCommand(sender, args);
    }

    private boolean handleListCommand(@NotNull CommandSender sender) {
        if (!sender.hasPermission(PERMISSION_LIST)) {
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

        Map<String, String> placeholders = new HashMap<>();
        InvestigationListMenuConfig listConfig = new InvestigationListMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getInvestigationListMenuConfig(),
                placeholders
        );
        InvestigationListMenu listMenu = new InvestigationListMenu(plugin, getInvestigationManager(), listConfig);

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(listMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }

        return true;
    }

    private boolean handleViewCommand(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission(PERMISSION_VIEW)) {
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
            // Console: show investigation details in text format
            sender.sendMessage(Component.text("=== Investigation: " + title + " ===", NamedTextColor.GOLD));
            sender.sendMessage(Component.text("UUID: " + investigation.getUniqueIdentifier(), NamedTextColor.WHITE));
            sender.sendMessage(Component.text("Status: " + investigation.getStatus().name(), NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Clues: " + investigation.getClues().size(), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("Suspects: " + investigation.getPerpetrators().size(), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("Victim: " + investigation.getVictim().getUniqueIdentifier(), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("Crime Location: " + investigation.getCrimeLocation().toVector(), NamedTextColor.GRAY));
            return true;
        }

        // Player: open the investigation detail menu based on type
        if (!(sender instanceof Player player)) {
            return false;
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

                MurderInvestigationMenu menu = getMurderInvestigationMenuWithName(investigation, placeholders, resolvedVictimName);

                io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
                if (dialog != null) {
                    player.showDialog(dialog);
                }
            });
        }).exceptionally(ex -> {
            plugin.getLogger().warning("Failed to resolve victim name for " + victimUuid + ": " + ex.getMessage());
            // Fallback: use UUID
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                String title = PlainTextComponentSerializer.plainText().serialize(investigation.getTitle());
                Map<String, String> placeholders = extractPlaceHolders(investigation, title, victimUuid);

                MurderInvestigationMenu menu = getMurderInvestigationMenuWithUniqueIdentifier(investigation, victimUuid, placeholders);

                io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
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
            @NotNull String resolvedVictimName
    )
    {
        MurderInvestigationMenuConfig config = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );

        return new MurderInvestigationMenu(
                plugin,
                investigation,
                config,
                getInvestigationManager(),
                resolvedVictimName
        );
    }

    private @NotNull MurderInvestigationMenu getMurderInvestigationMenuWithUniqueIdentifier(
            @NotNull MurderInvestigation investigation,
            @NotNull UUID victimUuid,
            @NotNull Map<String, String> placeholders) {
        String fallbackVictimName = victimUuid.toString().substring(0, 8);
        MurderInvestigationMenuConfig config = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );

        return new MurderInvestigationMenu(
                plugin,
                investigation,
                config,
                getInvestigationManager(),
                fallbackVictimName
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
