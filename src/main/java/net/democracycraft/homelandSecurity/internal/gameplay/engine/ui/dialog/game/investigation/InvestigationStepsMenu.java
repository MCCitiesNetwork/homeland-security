package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationStepsMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * A detective's path through one case: one row per step, each marked done, in progress or locked,
 * each opening the step's detail screen.
 * <p>
 * Personal: completion is asked for this detective, so two detectives on the same case can be on
 * different steps. Completion comes from the progress ledger, so it is resolved before the screen
 * is built, and rendering stays synchronous. Completion lives in the ledger, not in this object, so
 * a screen that is shown again asks again, through {@link #reload}.
 * <p>
 * Also carries the button that pins the case to the detective's action bar.
 */
public class InvestigationStepsMenu implements SingleCaseScreen {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull InvestigationManager investigationManager;
    private final @NotNull Player detective;
    private final @NotNull List<InvestigationStep<MurderInvestigation>> steps;
    private final @NotNull List<Boolean> completed;
    private final int currentIndex;
    /**
     * Opened from a case shown read-only. This only feeds {@link #mayChange()}, which is what the
     * screen asks before anything here changes what the detective follows.
     */
    private final boolean openedForReview;

    private @Nullable InvestigationStepsMenuConfig config;

    private InvestigationStepsMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationManager investigationManager,
            @NotNull Player detective,
            @NotNull List<InvestigationStep<MurderInvestigation>> steps,
            @NotNull List<Boolean> completed,
            int currentIndex,
            boolean openedForReview
    ) {
        this.plugin = plugin;
        this.investigation = investigation;
        this.investigationManager = investigationManager;
        this.detective = detective;
        this.steps = steps;
        this.completed = completed;
        this.currentIndex = currentIndex;
        this.openedForReview = openedForReview;
    }

    /** The steps and whether the detective has completed each, as of one lookup. */
    private record Resolved(List<InvestigationStep<MurderInvestigation>> steps, List<Boolean> completed) {
    }

    /**
     * Resolves every step's completion for this detective. Also refreshes the step manager's cache,
     * so the screen and the action bar agree about which step is current. Main thread. The result
     * completes on whichever thread the last lookup does.
     */
    private static @NotNull CompletableFuture<Resolved> resolve(
            @NotNull Player detective,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            boolean openedForReview
    ) {
        InvestigationManager investigationManager = plugin.getInvestigationManager();
        List<InvestigationStep<MurderInvestigation>> steps = plugin.getDetectiveStepManager().getSteps(investigation);

        List<CompletableFuture<Boolean>> completionLookups = steps.stream()
                .map(step -> step.isCompleted(detective, investigation)
                        .exceptionally(_ -> false))
                .toList();

        // A case shown read-only, or one voided while its screen sat open, is out of the game, so
        // the action bar is left alone.
        if (InvestigationScreens.mayChange(openedForReview, investigationManager, investigation)) {
            plugin.getDetectiveStepManager().refresh(detective, investigation);
        }

        return CompletableFuture.allOf(completionLookups.toArray(new CompletableFuture<?>[0])).thenApply(_ ->
                new Resolved(steps, completionLookups.stream().map(lookup -> lookup.getNow(false)).toList()));
    }

    /** The screen for what was resolved. */
    private static @NotNull InvestigationStepsMenu menu(
            @NotNull Player detective,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            boolean openedForReview,
            @NotNull Resolved resolved
    ) {
        int currentIndex = resolved.completed().indexOf(false); // -1 = everything done
        return new InvestigationStepsMenu(plugin, investigation, plugin.getInvestigationManager(), detective,
                resolved.steps(), resolved.completed(), currentIndex, openedForReview);
    }

    /**
     * Opens the steps screen on top of whatever the detective is looking at.
     *
     * @param openedForReview true for a case shown read-only, which may not be changed from here
     */
    public static void open(
            @NotNull Player detective,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            boolean openedForReview
    ) {
        MenuNavigator.show(plugin, detective, MenuNavigator.Placement.ON_TOP,
                load(detective, plugin, investigation, openedForReview));
    }

    /** The steps resolved for this detective, and the screen that shows them. Main thread. */
    private static @NotNull Pending<Resolved> load(
            @NotNull Player detective,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            boolean openedForReview
    ) {
        CompletableFuture<Resolved> resolving;
        try {
            resolving = resolve(detective, plugin, investigation, openedForReview);
        } catch (RuntimeException failure) {
            resolving = CompletableFuture.failedFuture(failure);
        }
        return new Pending<>(resolving,
                resolved -> Opening.screen(menu(detective, plugin, investigation, openedForReview, resolved)));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new InvestigationStepsMenu(plugin, investigation, investigationManager, detective,
                steps, completed, currentIndex, openedForReview);
    }

    /** A screen put back on the trail resolves the steps again: what it holds can be out of date. */
    @Override
    public @NotNull Reload reload(@NotNull Player player) {
        return Reload.of(plugin, player, load(detective, plugin, investigation, openedForReview));
    }

    @Override
    public @NotNull Component subject() {
        return new ScreenText<>(plugin.getInvestigationMenuConfigProvider().getInvestigationStepsMenuConfig(),
                CaseScreens.titlePlaceholders(investigation)).title();
    }

    private @NotNull InvestigationStepsMenuConfig config() {
        if (config == null) {
            config = new InvestigationStepsMenuConfig(
                    plugin.getInvestigationMenuConfigProvider().getInvestigationStepsMenuConfig(),
                    investigation.getPlaceholders());
        }
        return config;
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        InvestigationStepsMenuConfig config = config();
        DialogStyle current = plugin.getDialogStyle();
        List<MenuButton> buttons = new ArrayList<>(stepButtons(current, config));
        buttons.add(trackButton(current, config));

        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, config.area(), config.title()),
                status,
                List.of(),
                List.of(),
                buttons,
                MenuDialogs.backExit(current, detective));
    }

    /** One row per step, each opening the step. */
    private @NotNull List<MenuButton> stepButtons(@NotNull DialogStyle current,
                                                  @NotNull InvestigationStepsMenuConfig config) {
        List<MenuButton> buttons = new ArrayList<>();

        for (int index = 0; index < steps.size(); index++) {
            InvestigationStep<MurderInvestigation> step = steps.get(index);

            InvestigationStepsMenuConfig.StepRowStatus rowStatus;
            if (Boolean.TRUE.equals(completed.get(index))) {
                rowStatus = InvestigationStepsMenuConfig.StepRowStatus.COMPLETED;
            } else if (index == currentIndex) {
                rowStatus = InvestigationStepsMenuConfig.StepRowStatus.CURRENT;
            } else {
                rowStatus = InvestigationStepsMenuConfig.StepRowStatus.PENDING;
            }

            Map<String, String> rowPlaceholders = new HashMap<>();
            rowPlaceholders.put("%step_number%", String.valueOf(step.getOrder()));
            rowPlaceholders.put("%total_steps%", String.valueOf(step.getTotalSteps()));
            rowPlaceholders.put("%step_name%",
                    PlainTextComponentSerializer.plainText().serialize(step.getName()));
            rowPlaceholders.put("%step_status%", config.statusLabel(rowStatus));

            buttons.add(MenuDialogs.button(current, ButtonRole.ROW,
                    config.text(config.settings().stepEntryMiniMessage(), rowPlaceholders), null,
                    (clicking, _) -> StepDetailMenu.open(clicking, plugin, investigation, step)));
        }

        return buttons;
    }

    /**
     * Whether this screen may change what the detective follows: the same answer the case screen
     * gives. See {@link InvestigationScreens#mayChange}.
     */
    private boolean mayChange() {
        return InvestigationScreens.mayChange(openedForReview, investigationManager, investigation);
    }

    private @Nullable MenuButton trackButton(@NotNull DialogStyle current, @NotNull InvestigationStepsMenuConfig config) {
        if (!mayChange() || alreadyTracked()) {
            return null;
        }
        return MenuDialogs.button(current, ButtonRole.SETTING, config.text(config.settings().trackLabel()), null,
                (clicking, _) -> {
                    // The case can have been voided while this sat on screen: shown again without Track,
                    // under the case screen's red line, rather than closing with nothing said.
                    if (!mayChange()) {
                        String victimName = PlayerNames.displayName(investigation.getVictim().getUniqueIdentifier());
                        MenuNavigator.replace(clicking, reopen(), InvestigationScreens.staleStatus(plugin,
                                InvestigationScreens.casePlaceholders(investigation, victimName)));
                        return;
                    }
                    // Pinning implies wanting the bar: a pin with the bar off would confirm and show nothing.
                    plugin.getDetectiveStepManager().pinInvestigation(clicking, investigation.getUniqueIdentifier());
                    plugin.getDetectiveStepManager().setActionBarEnabled(clicking, true);
                    MenuNavigator.complete(clicking,
                            StatusLine.ok(config.text(config.settings().trackedStatusMiniMessage())));
                });
    }

    /** Whether the action bar already follows this case, so Track would change nothing. */
    private boolean alreadyTracked() {
        UUID viewer = detective.getUniqueId();
        return plugin.getDetectiveStepManager().isActionBarEnabled(viewer)
                && plugin.getDetectiveStepManager().getFollowedInvestigation(viewer)
                        .filter(investigation.getUniqueIdentifier()::equals).isPresent();
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
