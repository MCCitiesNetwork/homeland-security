package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.scanner;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationAccessHelper;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.ItemClueScannerMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.ItemClueMenu;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Displays details for a single ItemClue and lets the detective scan it.
 * Navigation: opened from InvestigationScannerAvailableCluesMenu; Back returns there.
 * </p>
 * Scanning goes through InvestigationAccessHelper, which records the scan (idempotent — safe to
 * call more than once), pays this clue's share of the analyze award on the first scan only, and
 * raises the progress notification and any section unlocks that award triggers.
 */
@Dialog
public class ItemClueScannerMenu extends ItemClueMenu<ItemClue, ItemClueScannerMenuConfig> {

    private final HomelandSecurity plugin;

    private final @NotNull InvestigationScanner scanner;

    public ItemClueScannerMenu(
            @NotNull ItemClue clue,
            @NotNull ItemClueScannerMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull InvestigationScanner scanner
    ) {
        super(clue, config);
        this.plugin = plugin;
        this.scanner = scanner;
    }

    @DialogButton(id = "scan_clue", order = 1)
    public ActionButton.Builder getScanClueButton() {
        return ActionButton.builder(config.getScanClueButtonLabel())
                .width(config.getScanClueButtonWidth());
    }

    @DialogButton(id = "back_to_list", order = 2)
    public ActionButton.Builder getBackToListButton() {
        return ActionButton.builder(config.getBackButtonLabel())
                .width(config.getBackButtonWidth());
    }

    /**
     * Scans the current clue: tracks discovery and awards points on first scan.
     */
    @DialogButtonHandler(buttonId = "scan_clue")
    public void onScanClueButtonClicked(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        // investigationScanner.scanClue resolves which investigation owns this clue
        Optional<Investigation<?, ?>> optionalInvestigation = scanner.scanClue(clue);

        if (optionalInvestigation.isPresent()) {
            Investigation<?, ?> clueInvestigation = optionalInvestigation.get();

            // Scanning is its own act, tracked and paid apart from brushing: the helper records the
            // scan, pays this clue's share of the analyze award once, and drives the progress
            // notification and section unlocks that every other award goes through.
            plugin.getInvestigationAccessHelper().awardAnalyzeEvidence(player, clueInvestigation, clue)
                    // Back on the main thread: the future may complete elsewhere, and consuming the
                    // evidence item mutates the inventory.
                    .thenAccept(analysis -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) {
                            return;
                        }
                        if (!analysis.isAllowed()) {
                            player.sendMessage(refusalMessage(analysis.eligibility(), clueInvestigation));
                        } else if (analysis.firstScan()) {
                            // Scanning hands the evidence over: the physical clue item leaves the
                            // detective's inventory with the scan that paid. A re-scan click
                            // consumes nothing, because it analyzes nothing.
                            consumeClueItem(player);
                            player.sendMessage(Component.text("Clue scanned and logged! +" + analysis.award() + " points", NamedTextColor.GREEN)
                                    .append(Component.newline())
                                    .append(Component.text("Investigation: ", NamedTextColor.GRAY))
                                    .append(clueInvestigation.getTitle()));
                        } else {
                            // Already scanned show info but no points.
                            player.sendMessage(Component.text("This clue has already been scanned.", NamedTextColor.YELLOW)
                                    .append(Component.newline())
                                    .append(Component.text("Investigation: ", NamedTextColor.GRAY))
                                    .append(clueInvestigation.getTitle()));
                        }

                        // Whatever the outcome, the detective lands back on the clue list - rebuilt,
                        // so it already reflects the scan - instead of being dropped out of the menu.
                        InvestigationScannerAvailableCluesMenu.open(player, plugin, scanner);
                    }))
                    .exceptionally(ex -> {
                        player.sendMessage(Component.text("Failed to log the clue scan: " + ex.getMessage(), NamedTextColor.RED));
                        return null;
                    });
        } else {
            player.sendMessage(Component.text(
                    "Could not identify the investigation associated with this clue.",
                    NamedTextColor.RED
            ));
            InvestigationScannerAvailableCluesMenu.open(player, plugin, scanner);
        }
    }

    /**
     * Removes one clue item matching this menu's clue from the detective's inventory - the item is
     * identified by the clue UUID in its persistent data, the same mark the scanner list resolves
     * clues by, so renames or lore edits cannot dodge the consumption.
     * <p>
     * One scan consumes one item. Finding none is fine and silent: the detective may have dropped
     * or stashed it between clicking and the scan resolving, and the scan itself already happened.
     */
    private void consumeClueItem(@NotNull Player player) {
        String clueId = clue.getUniqueIdentifier().toString();
        var inventory = player.getInventory();
        var contents = inventory.getContents();

        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack stack = contents[slot];
            if (stack == null || stack.isEmpty()) {
                continue;
            }

            String stampedClueId = stack.getPersistentDataContainer().get(
                    HomelandSecurityNamespacedKey.CLUE.getKey(),
                    PersistentDataType.STRING);
            if (stampedClueId == null || !stampedClueId.equalsIgnoreCase(clueId)) {
                continue;
            }

            if (stack.getAmount() > 1) {
                stack.setAmount(stack.getAmount() - 1);
            } else {
                inventory.setItem(slot, null);
            }
            return;
        }
    }

    /**
     * Explains why a scan was refused. Kept here rather than in the helper because the helper
     * reports a reason, not a sentence: the same refusal reads differently to a detective and to a
     * bystander who picked the evidence up.
     */
    private @NotNull Component refusalMessage(
            @NotNull InvestigationAccessHelper.ProgressEligibility eligibility,
            @NotNull Investigation<?, ?> investigation
    ) {
        Component reason = switch (eligibility) {
            case CASE_CLOSED -> Component.text("This case is closed. Its evidence is no longer worth analyzing.", NamedTextColor.YELLOW);
            case NOT_A_DETECTIVE -> Component.text("You are not assigned to this investigation, so you cannot analyze its evidence.", NamedTextColor.RED);
            case ALLOWED -> Component.empty();
        };

        return reason
                .append(Component.newline())
                .append(Component.text("Investigation: ", NamedTextColor.GRAY))
                .append(investigation.getTitle());
    }

    /**
     * Returns the player to InvestigationScannerAvailableCluesMenu, rebuilt so the clue list
     * reflects the scan that may have just happened (dialogs have no in-place refresh).
     */
    @DialogButtonHandler(buttonId = "back_to_list")
    public void onBackToListButtonClicked(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        InvestigationScannerAvailableCluesMenu.open(player, plugin, scanner);
    }
}