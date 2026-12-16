package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.InvestigationStep;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.SingleCaseScreen;
import io.papermc.paper.dialog.Dialog;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    private final @NotNull InvestigationHost plugin;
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
            @NotNull InvestigationHost plugin,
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
    private record Resolved(@NotNull List<InvestigationStep<MurderInvestigation>> steps, @NotNull List<Boolean> completed) {
    }

    /**
     * Resolves every step's completion for this detective. Also refreshes the step manager's cache,
     * so the screen and the action bar agree about which step is current. Main thread. The result
     * completes on whichever thread the last lookup does.
     */
    private static @NotNull CompletableFuture<Resolved> resolve(
            @NotNull Player detective,
            @NotNull InvestigationHost plugin,
            @NotNull MurderInvestigation investigation,
            boolean openedForReview
    ) {
        InvestigationManager investigationManager = plugin.investigationManager();
        List<InvestigationStep<MurderInvestigation>> steps = plugin.detectiveStepManager().getSteps(investigation);

        List<CompletableFuture<Boolean>> completionLookups = steps.stream()
                .map(step -> step.isCompleted(detective, investigation)
                        .exceptionally(_ -> false))
                .toList();

        // A case shown read-only, or one voided while its screen sat open, is out of the game, so
        // the action bar is left alone.
        if (InvestigationScreens.mayChange(openedForReview, investigationManager, investigation)) {
            plugin.detectiveStepManager().refresh(detective, investigation);
        }

        return CompletableFuture.allOf(completionLookups.toArray(new CompletableFuture<?>[0])).thenApply(_ ->
                new Resolved(steps, completionLookups.stream().map(lookup -> lookup.getNow(false)).toList()));
    }

    /** The screen for what was resolved. */
    private static @NotNull InvestigationStepsMenu menu(
            @NotNull Player detective,
            @NotNull InvestigationHost plugin,
            @NotNull MurderInvestigation investigation,
            boolean openedForReview,
            @NotNull Resolved resolved
    ) {
        int currentIndex = resolved.completed().indexOf(false); // -1 = everything done
        return new InvestigationStepsMenu(plugin, investigation, plugin.investigationManager(), detective,
                resolved.steps(), resolved.completed(), currentIndex, openedForReview);
    }

    /**
     * Opens the steps screen on top of whatever the detective is looking at.
     *
     * @param openedForReview true for a case shown read-only, which may not be changed from here
     */
    public static void open(
            @NotNull Player detective,
            @NotNull InvestigationHost plugin,
            @NotNull MurderInvestigation investigation,
            boolean openedForReview
    ) {
        MenuNavigator.show(plugin, detective, MenuNavigator.Placement.ON_TOP,
                load(detective, plugin, investigation, openedForReview));
    }

    /** The steps resolved for this detective, and the screen that shows them. Main thread. */
    private static @NotNull Pending<Resolved> load(
            @NotNull Player detective,
            @NotNull InvestigationHost plugin,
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
    public @NotNull Optional<Reload> reload(@NotNull Player player) {
        return Optional.of(Reload.of(plugin, player, load(detective, plugin, investigation, openedForReview)));
    }

    @Override
    public @NotNull Component subject() {
        return new ScreenText<>(plugin.investigationMenuConfigProvider().investigationStepsMenuConfig(),
                CaseScreens.titlePlaceholders(investigation)).title();
    }

    private @NotNull InvestigationStepsMenuConfig config() {
        if (config == null) {
            config = new InvestigationStepsMenuConfig(
                    plugin.investigationMenuConfigProvider().investigationStepsMenuConfig(),
                    investigation.placeholders());
        }
        return config;
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        InvestigationStepsMenuConfig config = config();
        DialogStyle current = plugin.dialogStyle();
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
            rowPlaceholders.put("%step_number%", String.valueOf(step.order()));
            rowPlaceholders.put("%total_steps%", String.valueOf(step.totalSteps()));
            rowPlaceholders.put("%step_name%",
                    PlainTextComponentSerializer.plainText().serialize(step.name()));
            rowPlaceholders.put("%step_status%", config.statusLabel(rowStatus));

            buttons.add(MenuDialogs.button(current, ButtonRole.ROW,
                    config.text(config.settings().stepEntryMiniMessage(), rowPlaceholders),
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

    private @NotNull MenuButton trackButton(@NotNull DialogStyle current, @NotNull InvestigationStepsMenuConfig config) {
        if (!mayChange() || alreadyTracked()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(current, ButtonRole.SETTING, config.text(config.settings().trackLabel()),
                (clicking, _) -> {
                    // The case can have been voided while this sat on screen: shown again without Track,
                    // under the case screen's red line, rather than closing with nothing said.
                    if (!mayChange()) {
                        String victimName = PlayerNames.displayName(investigation.victim().uniqueIdentifier());
                        MenuNavigator.replace(clicking, reopen(), InvestigationScreens.staleStatus(plugin.investigationMenuConfigProvider(),
                                InvestigationScreens.casePlaceholders(investigation, victimName)));
                        return;
                    }
                    // Pinning implies wanting the bar: a pin with the bar off would confirm and show nothing.
                    plugin.detectiveStepManager().pinInvestigation(clicking, investigation.uniqueIdentifier());
                    plugin.detectiveStepManager().setActionBarEnabled(clicking, true);
                    MenuNavigator.complete(clicking,
                            StatusLine.ok(config.text(config.settings().trackedStatusMiniMessage())));
                });
    }

    /** Whether the action bar already follows this case, so Track would change nothing. */
    private boolean alreadyTracked() {
        UUID viewer = detective.getUniqueId();
        return plugin.detectiveStepManager().isActionBarEnabled(viewer)
                && plugin.detectiveStepManager().getFollowedInvestigation(viewer)
                        .filter(investigation.uniqueIdentifier()::equals).isPresent();
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.uniqueIdentifier();
    }
}
