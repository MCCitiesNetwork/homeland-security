package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationAccessHelper;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import net.democracycraft.homelandSecurity.api.service.DirectionService;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.LockedFeatureNotificationDialog;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.InvestigationCelebration;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoider;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidRefusal;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidReplies;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.ReplayAccess;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

/**
 * The case screen of a murder: what is known about it, and the way into each part of the case.
 * <p>
 * Buttons that open a screen come first, then the actions, then the ones that cannot be undone.
 */
public class MurderInvestigationMenu implements SingleCaseScreen {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull InvestigationManager investigationManager;
    private final @NotNull String victimName;
    private final @NotNull Player player;
    /**
     * Opened read-only: from the Voided list to review the case, or from another detective's row on
     * the case board. The case can be a copy read back for review and never registered. This only
     * feeds {@link #mayChange()}; the screen asks that, never this.
     */
    private final boolean openedForReview;

    /** The case's placeholders, worked out the first time they are needed. */
    private @Nullable Map<String, String> placeholders;
    private @Nullable ScreenText<MurderInvestigationMenuSettings> text;

    /**
     * @param openedForReview true to open the case read-only, with nothing on it that changes the case
     */
    public MurderInvestigationMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            @NotNull Player player,
            boolean openedForReview) {
        this.plugin = plugin;
        this.investigation = investigation;
        this.investigationManager = plugin.getInvestigationManager();
        this.victimName = victimName;
        this.player = player;
        this.openedForReview = openedForReview;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new MurderInvestigationMenu(plugin, investigation, victimName, player, openedForReview);
    }

    /**
     * The title, bound with the three values it needs. Every screen opened from this one asks for it
     * to name its Back button, and the case's whole placeholder set walks the fight and resolves
     * every participant's name.
     */
    @Override
    public @NotNull Component subject() {
        Map<String, String> titleValues = new HashMap<>(CaseScreens.titlePlaceholders(investigation));
        titleValues.put("%victim_name%", victimName);
        return new ScreenText<>(settings(), titleValues).title();
    }

    private @NotNull MurderInvestigationMenuSettings settings() {
        return plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig();
    }

    /** The case's placeholders, with the victim's resolved name. */
    private @NotNull Map<String, String> placeholders() {
        if (placeholders == null) {
            placeholders = InvestigationScreens.casePlaceholders(investigation, victimName);
        }
        return placeholders;
    }

    private @NotNull ScreenText<MurderInvestigationMenuSettings> text() {
        if (text == null) {
            text = new ScreenText<>(settings(), placeholders());
        }
        return text;
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        ScreenText<MurderInvestigationMenuSettings> text = text();
        MurderInvestigationMenuSettings settings = text.settings();
        DialogStyle current = plugin.getDialogStyle();
        boolean mayChange = mayChange();
        InvestigationAccessHelper access = plugin.getInvestigationAccessHelper();

        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                Arrays.asList(
                        MenuDialogs.text(current, text.text(settings.investigationNameMiniMessage())),
                        MenuDialogs.text(current,
                                CaseScreens.statusLine(text, settings.investigationStatusMiniMessage(), investigation)),
                        MenuDialogs.text(current, text.text(settings.deathCauseMiniMessage())),
                        MenuDialogs.text(current, text.text(settings.crimeLocationMiniMessage())),
                        MenuDialogs.text(current, text.text(settings.incidentMiniMessage())),
                        selfDefence(current, text)),
                List.of(),
                Arrays.asList(
                        gated(current, ButtonRole.OPEN, text.text(settings.evidenceLabel()), null,
                                InvestigationSection.CLUES, access::canViewClues, this::openEvidence),
                        gated(current, ButtonRole.OPEN, text.text(settings.suspectsLabel()), null,
                                InvestigationSection.SUSPECTS, access::canViewSuspects, this::openSuspects),
                        gated(current, ButtonRole.OPEN, text.text(settings.attacksLabel()), null,
                                InvestigationSection.FIGHT_DETAILS, access::canViewFightDetails, this::openAttacks),
                        stepsButton(current, text),
                        caseAdminButton(current, text, mayChange),
                        gated(current, ButtonRole.ACTION, text.text(settings.crimeSceneLabel()), null,
                                InvestigationSection.CRIME_SCENE, access::canAccessCrimeScene, this::guideToScene),
                        replayButton(current, text),
                        solveButton(current, text, mayChange),
                        dropButton(current, text, mayChange),
                        voidButton(current, text, mayChange)),
                MenuDialogs.backExit(current, player));
    }

    /**
     * Whether this screen may change the case: it was not opened read-only, and the case on it is
     * still the one in play. Every button that changes the case asks this when the screen is built,
     * and its handler asks again on click.
     */
    private boolean mayChange() {
        return InvestigationScreens.mayChange(openedForReview, investigationManager, investigation);
    }

    /**
     * The case changed under this screen: shows it again as it stands now, with a red line, so the
     * button that no longer applies is gone and the click is not left looking dead.
     */
    private void showStale(@NotNull Player clicking) {
        MenuNavigator.replace(clicking, reopen(), InvestigationScreens.staleStatus(plugin, placeholders()));
    }

    /** Only shown when self-defence was established. */
    private @Nullable DialogBody selfDefence(@NotNull DialogStyle current,
                                             @NotNull ScreenText<MurderInvestigationMenuSettings> text) {
        return investigation.isSelfDefence()
                ? MenuDialogs.text(current, text.text(text.settings().selfDefenceMiniMessage()))
                : null;
    }

    /**
     * A button gated on the detective's progress. Until it is unlocked its label is obfuscated, and
     * a click shows how far they are from unlocking it. The gate is asked again on click.
     */
    private @Nullable MenuButton gated(
            @NotNull DialogStyle current,
            @NotNull ButtonRole role,
            @NotNull Component label,
            @Nullable Component tooltip,
            @NotNull InvestigationSection section,
            @NotNull BiPredicate<Player, MurderInvestigation> unlocked,
            @NotNull Consumer<Player> action) {
        Component shown = unlocked.test(player, investigation) ? label : label.decorate(TextDecoration.OBFUSCATED);
        return MenuDialogs.button(current, role, shown, tooltip, (clicking, _) -> {
            if (unlocked.test(clicking, investigation)) {
                action.accept(clicking);
            } else {
                showLocked(clicking, section);
            }
        });
    }

    /** Opens the screen saying how far the detective is from unlocking {@code section}. */
    private void showLocked(@NotNull Player clicking, @NotNull InvestigationSection section) {
        InvestigationAccessHelper access = plugin.getInvestigationAccessHelper();
        int required = access.getRequiredProgress(section);
        Map<String, String> casePlaceholders = placeholders();
        MenuNavigator.show(plugin, clicking, MenuNavigator.Placement.ON_TOP,
                access.getProgress(clicking, investigation), progress ->
                        Opening.screen(new LockedFeatureNotificationDialog(plugin, section, progress, required,
                                clicking, casePlaceholders)));
    }

    private void openEvidence(@NotNull Player clicking) {
        MenuNavigator.open(clicking,
                new MurderInvestigationClueListMenu(plugin, investigation, victimName, clicking, ListView.FIRST));
    }

    private void openSuspects(@NotNull Player clicking) {
        MenuNavigator.open(clicking,
                new MurderInvestigationSuspectListMenu(plugin, investigation, victimName, clicking, ListView.FIRST));
    }

    private void openAttacks(@NotNull Player clicking) {
        MenuNavigator.open(clicking, new AttackListMenu(plugin, investigation, clicking, ListView.FIRST));
    }

    /**
     * Guidance, not a teleport: the Directions boss bar points the detective at the crime location
     * and they walk there themselves. This puts the player in the world, so the screen closes and
     * the result goes to chat.
     */
    private void guideToScene(@NotNull Player clicking) {
        Optional<DirectionService> directions = plugin.findDirectionService();
        if (directions.isEmpty()) {
            // The direction service is not built yet. No case screen can realistically be open this
            // early, so the click does nothing rather than claim a guidance that never started.
            return;
        }
        Location crimeLocation = investigation.getCrimeLocation();
        directions.get().startGuidance(clicking, crimeLocation);

        // Without the Directions plugin the start does nothing, so the destination the service
        // reports back is what says a boss bar is really on screen. With none, the line gives the
        // coordinates to walk to instead.
        if (crimeLocation.equals(directions.get().getGuidanceDestination(clicking))) {
            Messages.send(clicking, MessageKeys.INVESTIGATION_GUIDED_TO_SCENE);
        } else {
            Messages.send(clicking, MessageKeys.INVESTIGATION_SCENE_GUIDANCE_UNAVAILABLE,
                    Messages.value("x", String.valueOf(crimeLocation.getBlockX())),
                    Messages.value("y", String.valueOf(crimeLocation.getBlockY())),
                    Messages.value("z", String.valueOf(crimeLocation.getBlockZ())));
        }
    }

    /** Steps are personal to a case's detectives, so nobody else gets the button. */
    private @Nullable MenuButton stepsButton(@NotNull DialogStyle current,
                                             @NotNull ScreenText<MurderInvestigationMenuSettings> text) {
        if (!investigation.isDetective(player.getUniqueId())) {
            return null;
        }
        return MenuDialogs.button(current, ButtonRole.OPEN, text.text(text.settings().stepsLabel()), null,
                (clicking, _) -> {
                    // The player can have been dropped from the case while this sat on screen.
                    if (!investigation.isDetective(clicking.getUniqueId())) {
                        showStale(clicking);
                        return;
                    }
                    InvestigationStepsMenu.open(clicking, plugin, investigation, openedForReview);
                });
    }

    /**
     * Opens Case Admin. Left out unless the screen may change the case and the viewer holds
     * {@code homelandsecurity.admin.tools}. On click the case is asked again, and Case Admin asks for
     * the node.
     */
    private @Nullable MenuButton caseAdminButton(@NotNull DialogStyle current,
                                                 @NotNull ScreenText<MurderInvestigationMenuSettings> text,
                                                 boolean mayChange) {
        if (!mayChange || !CaseAdminMenu.access(plugin, player, investigation).mayOpen()) {
            return null;
        }
        return MenuDialogs.button(current, ButtonRole.OPEN, text.text(text.settings().caseAdminLabel()), null,
                (clicking, _) -> {
                    if (!mayChange()) {
                        showStale(clicking);
                        return;
                    }
                    CaseAdminMenu.open(clicking, plugin, investigation, victimName);
                });
    }

    /**
     * Only somebody who may watch this case's replay gets the button, and only once the replay
     * manager is built. The replay puts the player in the world, so the screen closes.
     */
    private @Nullable MenuButton replayButton(@NotNull DialogStyle current,
                                              @NotNull ScreenText<MurderInvestigationMenuSettings> text) {
        if (plugin.findReplayManager().isEmpty()) {
            return null;
        }
        return MenuDialogs.button(current, ButtonRole.ACTION, text.text(text.settings().replayLabel()), null,
                player, viewer -> ReplayAccess.mayWatch(viewer, investigation),
                (clicking, _) -> {
                    // The manager reports preparing, started and every refusal in chat.
                    plugin.findReplayManager().ifPresent(replays -> {
                        clicking.closeDialog();
                        replays.startOrJoin(investigation, clicking);
                    });
                });
    }

    /**
     * Only a searched case can be solved, so any other status gets no button. The status is on the
     * screen already. Until the detective has the progress to solve it the label is obfuscated.
     */
    private @Nullable MenuButton solveButton(@NotNull DialogStyle current,
                                             @NotNull ScreenText<MurderInvestigationMenuSettings> text,
                                             boolean mayChange) {
        if (!mayChange || investigation.getStatus() != InvestigationStatus.SEARCHED) {
            return null;
        }
        return gated(current, ButtonRole.ACTION, text.text(text.settings().solveLabel()),
                text.text(text.settings().closeInvestigationButtonTooltipMiniMessage()),
                InvestigationSection.SOLVE_CASE, plugin.getInvestigationAccessHelper()::canSolveCase, this::solve);
    }

    /**
     * Marks the case solved and leaves it, landing where {@link CaseScreens#leaveCase} says. A COLD
     * case keeps its detectives and their progress, so without the status check it could be revived
     * into SOLVED and hand out wanted points for an archived investigation.
     */
    private void solve(@NotNull Player solving) {
        if (!mayChange() || investigation.getStatus() != InvestigationStatus.SEARCHED) {
            showStale(solving);
            return;
        }
        Component solved = text().text(text().settings().solvedStatusMiniMessage());
        // setStatus saves through onMutate; another save here would write twice.
        investigation.setStatus(InvestigationStatus.SOLVED);
        // Fired before the progress rows are deleted: the action bar reports the detective's final
        // progress on the case.
        InvestigationCelebration.celebrateSolved(plugin, solving, investigation, victimName);
        // A solved case has no live progress left; without this the sessions stay RUNNING in the
        // database and are restored on every boot.
        plugin.getInvestigationProgressManager()
                .deleteAllProgressForInvestigation(investigation.getUniqueIdentifier());
        CaseScreens.leaveCase(solving, plugin, investigation.getUniqueIdentifier(), StatusLine.ok(solved));
    }

    /** Only a detective on an open case can hand it back. */
    private @Nullable MenuButton dropButton(@NotNull DialogStyle current,
                                            @NotNull ScreenText<MurderInvestigationMenuSettings> text,
                                            boolean mayChange) {
        if (!mayDrop(mayChange, player)) {
            return null;
        }
        return MenuDialogs.button(current, ButtonRole.IRREVERSIBLE, text.text(text.settings().dropLabel()),
                text.text(text.settings().dropInvestigationButtonTooltipMiniMessage()), (clicking, _) -> {
                    // The case can have been taken away, solved, gone cold or voided while this sat on screen.
                    if (!mayDrop(mayChange(), clicking)) {
                        showStale(clicking);
                        return;
                    }
                    Component dropped = text().text(text().settings().droppedStatusMiniMessage());
                    plugin.getInvestigationLifecycleService().releaseToReported(investigation, "you dropped the case");
                    CaseScreens.leaveCase(clicking, plugin, investigation.getUniqueIdentifier(),
                            StatusLine.ok(dropped));
                });
    }

    private boolean mayDrop(boolean mayChange, @NotNull Player detective) {
        return mayChange && investigation.getStatus() == InvestigationStatus.OPEN
                && investigation.isDetective(detective.getUniqueId());
    }

    /**
     * Opens the void confirmation. Left out unless the screen may change the case, the viewer holds
     * the node, and the voider would take the case now. Nothing about it is earned, so it is never
     * shown locked. The confirmation asks for the node again.
     */
    private @Nullable MenuButton voidButton(@NotNull DialogStyle current,
                                            @NotNull ScreenText<MurderInvestigationMenuSettings> text,
                                            boolean mayChange) {
        if (!mayChange || !HomelandSecurityPermission.VOID.has(player)) {
            return null;
        }
        boolean available = plugin.findRecordVoider()
                .filter(voider -> voider.caseRefusal(investigation).isEmpty())
                .isPresent();
        if (!available) {
            return null;
        }
        return MenuDialogs.button(current, ButtonRole.IRREVERSIBLE, text.text(text.settings().voidLabel()), null,
                (clicking, _) -> plugin.findRecordVoider().ifPresent(voider -> openVoidCase(clicking, voider)));
    }

    private void openVoidCase(@NotNull Player clicking, @NotNull RecordVoider voider) {
        // The case can have been voided, deleted or unloaded while this sat on screen.
        if (!mayChange()) {
            showStale(clicking);
            return;
        }
        Optional<VoidRefusal> refusal = voider.caseRefusal(investigation);
        if (refusal.isPresent()) {
            MenuNavigator.complete(clicking, StatusLine.error(VoidReplies.refusalText(refusal.get())));
            return;
        }
        VoidCaseConfirmMenu.open(clicking, plugin, voider, investigation, victimName);
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
