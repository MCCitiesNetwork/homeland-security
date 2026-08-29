package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.scanner;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerMainMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.ToolMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;

@Dialog
public class InvestigationScannerToolMainMenu extends ToolMenu<InvestigationScanner, InvestigationScannerMainMenuConfig> {

    private final InvestigationManager investigationManager;
    private final HomelandSecurity plugin;

    public InvestigationScannerToolMainMenu(
            @NotNull InvestigationScanner tool,
            @NotNull InvestigationScannerMainMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull HomelandSecurity plugin
    ) {
        super(tool, config);
        this.investigationManager = investigationManager;
        this.plugin = plugin;

    }

    @DialogButton(id = "open_available_clues_menu", order = 1)
    ActionButton.Builder openAvailableCluesMenuButton() {
        return ActionButton.builder(
                config.openAvailableCluesMenuButtonText()
        ).width(config.openAvailableCluesMenuButtonWidth());
    }

    /**
     * Opens the available clues list.
     * Shows active session summary first, then opens InvestigationScannerAvailableCluesMenu.
     */
    @DialogButtonHandler(buttonId = "open_available_clues_menu")
    void onOpenAvailableCluesMenuButtonClicked(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        InvestigationProgressManager progressManager = HomelandSecurity.getInstance().getInvestigationProgressManager();

        progressManager.loadProgress(player).thenAccept(userSessions -> {
            if (!userSessions.isEmpty()) {
                // Show a brief session summary before entering the list
                InvestigationProgressSessionDto session = userSessions.iterator().next();

                long elapsedMinutes = TimeUnit.MILLISECONDS.toMinutes(
                        System.currentTimeMillis() - session.startedAt()
                );

                Investigation<?, ?> investigation = investigationManager.getInvestigation(session.investigationId());
                String investigationTitle = investigation != null
                        ? PlainTextComponentSerializer.plainText().serialize(investigation.getTitle())
                        : "Unknown Investigation";

                player.sendMessage(Component.empty()
                        .append(Component.text("Active Investigation: ", NamedTextColor.GOLD))
                        .append(Component.text(investigationTitle, NamedTextColor.YELLOW))
                        .append(Component.newline())
                        .append(Component.text("Points: ", NamedTextColor.GRAY))
                        .append(Component.text(session.points(), NamedTextColor.GREEN))
                        .append(Component.text(" | ", NamedTextColor.GRAY))
                        .append(Component.text("Clues Found: ", NamedTextColor.GRAY))
                        .append(Component.text(session.cluesFound(), NamedTextColor.GREEN))
                        .append(Component.newline())
                        .append(Component.text("Session Time: " + elapsedMinutes + "m", NamedTextColor.GRAY))
                        .append(Component.newline()));
            }

            // Open the clue list individual clue menus are opened from there.
            openClueListMenu(player);

        }).exceptionally(ex -> {
            player.sendMessage(Component.text("Failed to load progress: " + ex.getMessage(), NamedTextColor.RED));
            return null;
        });
    }

    /**
     * Builds and shows InvestigationScannerAvailableCluesMenu for the given player. The menu
     * resolves scan status asynchronously before showing itself.
     */
    private void openClueListMenu(@NotNull Player player) {
        InvestigationScannerAvailableCluesMenu.open(player, plugin, this.tool);
    }
}