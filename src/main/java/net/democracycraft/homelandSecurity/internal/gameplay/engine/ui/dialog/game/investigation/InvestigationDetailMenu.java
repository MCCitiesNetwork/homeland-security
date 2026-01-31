package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationClueListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationSuspectListMenuConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Menu that displays detailed information about a specific investigation.
 * Provides navigation to clues, suspects, victim info, and crime scene.
 */
@Dialog
public class InvestigationDetailMenu extends InvestigationMenu<Investigation<?, ?>, InvestigationDetailMenuConfig> {

    private final InvestigationManager investigationManager;

    public InvestigationDetailMenu(
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationDetailMenuConfig config,
            @NotNull InvestigationManager investigationManager) {
        super(investigation, config);
        this.investigationManager = investigationManager;
    }

    @DialogBody(id = "victim_info", order = 4)
    public PlainMessageDialogBody getVictimInfo() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getVictimInfo(), config.getVictimInfoWidth());
    }

    @DialogBody(id = "clue_count", order = 5)
    public PlainMessageDialogBody getClueCount() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getClueCount(), config.getClueCountWidth());
    }

    @DialogButton(id = "view_clues", order = 1)
    public ActionButton.Builder getViewCluesButton() {
        return ActionButton.builder(config.getViewCluesButton())
                .width(config.getViewCluesButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_clues")
    public void handleViewClues(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        // TODO only for detectives actively working on the case
        InvestigationClueListMenuConfig clueListConfig = InvestigationClueListMenuConfig.createTestConfig();
        InvestigationClueListMenu clueListMenu = new InvestigationClueListMenu(
                investigation,
                clueListConfig,
                investigationManager,
                0,
                5
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(clueListMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "view_suspects", order = 2)
    public ActionButton.Builder getViewSuspectsButton() {
        return ActionButton.builder(config.getViewSuspectsButton())
                .width(config.getViewSuspectsButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_suspects")
    public void handleViewSuspects(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        InvestigationSuspectListMenuConfig suspectListConfig = InvestigationSuspectListMenuConfig.createTestConfig();
        InvestigationSuspectListMenu suspectListMenu = new InvestigationSuspectListMenu(
                investigation,
                suspectListConfig,
                investigationManager,
                0,
                5
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(suspectListMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "view_victim", order = 3)
    public ActionButton.Builder getViewVictimButton() {
        return ActionButton.builder(config.getViewVictimButton())
                .width(config.getViewVictimButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_victim")
    public void handleViewVictim(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (investigation.getVictim() == null) {
            player.sendMessage(Component.text("No victim information available.").color(NamedTextColor.RED));
            return;
        }

        // TODO: Implement victim detail menu
        player.sendMessage(Component.text("Victim: " + investigation.getVictim().uniqueIdentifier()).color(NamedTextColor.GOLD));
    }

    @DialogButton(id = "view_crime_scene", order = 4)
    public ActionButton.Builder getViewCrimeSceneButton() {
        return ActionButton.builder(config.getViewCrimeSceneButton())
                .width(config.getViewCrimeSceneButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_crime_scene")
    public void handleViewCrimeScene(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        // Teleport player to crime scene
        player.teleport(investigation.getCrimeLocation());
        player.sendMessage(Component.text("Teleported to crime scene.").color(NamedTextColor.GOLD));
    }

    @DialogButton(id = "close_investigation", order = 5)
    public ActionButton.Builder getCloseInvestigationButton() {
        return ActionButton.builder(config.getCloseInvestigationButton())
                .width(config.getCloseInvestigationButtonWidth());
    }

    @DialogButtonHandler(buttonId = "close_investigation")
    public void handleCloseInvestigation(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (investigation.getStatus() == InvestigationStatus.CLOSED) {
            player.sendMessage(Component.text("Investigation is already closed.").color(NamedTextColor.RED));
            return;
        }

        investigation.setStatus(InvestigationStatus.CLOSED);
        investigationManager.saveAsync(investigation);
        player.sendMessage(Component.text("Investigation closed successfully.").color(NamedTextColor.GREEN));
    }

    @DialogButton(id = "back", order = 6)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        InvestigationListMenuConfig listConfig = InvestigationListMenuConfig.createTestConfig();
        InvestigationListMenu listMenu = new InvestigationListMenu(investigationManager, listConfig);

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(listMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}

