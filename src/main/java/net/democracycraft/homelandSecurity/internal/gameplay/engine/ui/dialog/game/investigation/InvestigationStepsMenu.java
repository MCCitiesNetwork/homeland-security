package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationStepsMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A detective's path through one investigation: one row per step, each marked completed, current or
 * pending, each opening the step's detail screen.
 * <p>
 * Personal by design - completion is asked for <em>this</em> detective, so two detectives of the
 * same case can be on different steps. Opened only through {@link #open}: completion states come
 * from the progress ledger, so they are resolved before the menu is built and rendering stays
 * synchronous (the scanner menu's resolve-then-show pattern).
 * <p>
 * Also carries the "track this" button that pins the investigation to the detective's action bar.
 */
@Dialog
public class InvestigationStepsMenu extends HomelandSecurityMenu<InvestigationStepsMenuConfig> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull InvestigationManager investigationManager;
    private final @NotNull String victimName;
    private final @NotNull List<InvestigationStep<MurderInvestigation>> steps;
    private final @NotNull List<Boolean> completed;
    private final int currentIndex;

    private InvestigationStepsMenu(
            @NotNull InvestigationStepsMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            @NotNull List<InvestigationStep<MurderInvestigation>> steps,
            @NotNull List<Boolean> completed,
            int currentIndex
    ) {
        super(config);
        this.plugin = plugin;
        this.investigation = investigation;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
        this.steps = steps;
        this.completed = completed;
        this.currentIndex = currentIndex;
    }

    /**
     * Resolves every step's completion for this detective, then builds and shows the menu on the
     * main thread. Also refreshes the step manager's cache: the screen and the action bar should
     * not disagree about which step is current.
     */
    public static void open(
            @NotNull Player detective,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName
    ) {
        List<InvestigationStep<MurderInvestigation>> steps = plugin.getDetectiveStepManager().getSteps(investigation);

        List<CompletableFuture<Boolean>> completionLookups = steps.stream()
                .map(step -> step.isCompleted(detective, investigation)
                        .exceptionally(_ -> false))
                .toList();

        plugin.getDetectiveStepManager().refresh(detective, investigation);

        CompletableFuture.allOf(completionLookups.toArray(new CompletableFuture[0]))
                .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!detective.isOnline()) {
                        return;
                    }

                    List<Boolean> completed = completionLookups.stream()
                            .map(lookup -> lookup.getNow(false))
                            .toList();

                    int currentIndex = completed.indexOf(false); // -1 = everything done

                    InvestigationStepsMenuConfig config = new InvestigationStepsMenuConfig(
                            plugin.getInvestigationMenuConfigProvider().getInvestigationStepsMenuConfig(),
                            investigation.getPlaceholders()
                    );

                    io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(new InvestigationStepsMenu(
                            config, plugin, investigation, investigationManager, victimName,
                            steps, completed, currentIndex));

                    if (dialog != null) {
                        detective.showDialog(dialog);
                    }
                }));
    }

    /**
     * One button per step. Rows are a button list, so each carries its own built action with the
     * step captured in the click lambda - nothing else tells them apart.
     */
    @DialogButton(id = "step_entries", order = 1)
    public List<ActionButton> getStepButtons() {
        List<ActionButton> buttons = new ArrayList<>();

        for (int index = 0; index < steps.size(); index++) {
            InvestigationStep<MurderInvestigation> step = steps.get(index);

            InvestigationStepsMenuConfig.StepRowStatus status;
            if (Boolean.TRUE.equals(completed.get(index))) {
                status = InvestigationStepsMenuConfig.StepRowStatus.COMPLETED;
            } else if (index == currentIndex) {
                status = InvestigationStepsMenuConfig.StepRowStatus.CURRENT;
            } else {
                status = InvestigationStepsMenuConfig.StepRowStatus.PENDING;
            }

            Map<String, String> rowPlaceholders = new HashMap<>();
            rowPlaceholders.put("%step_number%", String.valueOf(step.getOrder()));
            rowPlaceholders.put("%total_steps%", String.valueOf(step.getTotalSteps()));
            rowPlaceholders.put("%step_name%",
                    PlainTextComponentSerializer.plainText().serialize(step.getName()));
            rowPlaceholders.put("%step_status%", config.renderStatusLabel(status));

            buttons.add(ActionButton.builder(config.getStepEntry(rowPlaceholders))
                    .width(config.getStepEntryWidth())
                    .action(DialogAction.customClick((_, audience) -> {
                        if (audience instanceof Player clicking) {
                            StepDetailMenu.open(clicking, plugin, investigation, investigationManager, victimName, step);
                        }
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }

        return buttons;
    }

    @DialogButton(id = "track_investigation", order = 2)
    public ActionButton.Builder getTrackButton() {
        return ActionButton.builder(config.getTrackButton())
                .width(config.getTrackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "track_investigation")
    public void handleTrack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player detective)) return;

        // Pinning implies wanting the bar: a pin with the bar off would confirm and show nothing.
        plugin.getDetectiveStepManager().pinInvestigation(detective, investigation.getUniqueIdentifier());
        plugin.getDetectiveStepManager().setActionBarEnabled(detective, true);

        if (config.hasTrackConfirmed()) {
            detective.sendMessage(config.getTrackConfirmed());
        } else {
            detective.sendMessage(Component.text("Your action bar now follows this investigation.", NamedTextColor.GREEN));
        }
    }

    @DialogButton(id = "back", order = 3)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player detective)) return;

        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%victim_name%", victimName);

        MurderInvestigationMenu detailMenu = new MurderInvestigationMenu(
                plugin,
                investigation,
                new MurderInvestigationMenuConfig(
                        plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                        placeholders),
                investigationManager,
                victimName,
                detective
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            detective.showDialog(dialog);
        }
    }
}
