package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationAccessHelper;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.LockedFeatureNotificationDialog;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.InvestigationCelebration;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.ReplayAccess;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Menu that displays detailed information about a murder investigation.
 * Extends InvestigationDetailMenu with murder-specific fields like fight details and death cause.
 */
@Dialog
public class MurderInvestigationMenu extends InvestigationMenu<MurderInvestigation, MurderInvestigationMenuConfig>
        implements NavigableMenu {



    private final HomelandSecurity plugin;
    private final InvestigationManager investigationManager;
    private final String victimName;
    private final Player player;

    public MurderInvestigationMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull MurderInvestigationMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            @NotNull Player player) {
        super(investigation, config);
        this.plugin = plugin;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
        this.player = player;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());
        placeholders.put("%victim_name%", victimName);

        return new MurderInvestigationMenu(
                plugin,
                investigation,
                new MurderInvestigationMenuConfig(
                        plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                        placeholders
                ),
                investigationManager,
                victimName,
                player
        );
    }

    @DialogBody(id = "crime_location", order = 4)
    public PlainMessageDialogBody getCrimeLocation() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getCrimeLocation(), config.getCrimeLocationWidth());
    }

    /**
     * When the fight happened and who was in it - the only facts the incident screen carried that
     * the case did not, which is why that screen is gone.
     */
    @DialogBody(id = "incident", order = 5)
    public PlainMessageDialogBody getIncident() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getIncident(), config.getIncidentWidth());
    }

    @DialogBody(id = "death_cause", order = 3)
    public PlainMessageDialogBody getDeathCause() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getDeathCause(), config.getDeathCauseWidth());
    }

    /**
     * Only rendered when self-defence was actually established. A line reading "Self-Defence: No"
     * answers a question nobody asked and pushed the facts that matter further down.
     */
    @DialogBody(id = "self_defence", order = 6)
    public PlainMessageDialogBody getSelfDefence() {
        if (!investigation.isSelfDefence()) {
            return null;
        }
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getSelfDefence(), config.getSelfDefenceWidth());
    }

    @DialogButton(id = "view_clues", order = 1)
    public ActionButton.Builder getViewCluesButton() {
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        Component label = config.getViewCluesButton();

        if (!accessHelper.canViewClues(player, investigation)) {
            label = label.decorate(TextDecoration.OBFUSCATED);
        }

        return ActionButton.builder(label)
                .width(config.getViewCluesButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_clues")
    public void handleViewClues(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // Check progress access
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        if (!accessHelper.canViewClues(player, investigation)) {
            int required = accessHelper.getRequiredProgress(InvestigationSection.CLUES);
            accessHelper.getProgress(player, investigation).thenAccept(current -> {
                // Show locked feature dialog with an OK that reopens this detail menu
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    LockedFeatureNotificationDialog dialog = new LockedFeatureNotificationDialog(
                            InvestigationSection.CLUES,
                            current,
                            required,
                            plugin.getLockedFeatureNotificationDialogConfig(),
                            p -> {
                                io.papermc.paper.dialog.Dialog d = DialogFactory.create(this);
                                if (d != null) {
                                    p.showDialog(d);
                                }
                            }
                    );

                    io.papermc.paper.dialog.Dialog d = DialogFactory.create(dialog);
                    if (d != null) {
                        player.showDialog(d);
                    }
                });
            });

            return;
        }

        Map<String, String> placeholders = investigation.getPlaceholders();
        InvestigationClueListMenuConfig clueListConfig = new InvestigationClueListMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getInvestigationClueListMenuConfig(),
                placeholders
        );
        MurderInvestigationClueListMenu clueListMenu = new MurderInvestigationClueListMenu(
                plugin,
                investigation,
                clueListConfig,
                investigationManager,
                victimName,
                0,
                5
        );

        MenuNavigator.open(player, clueListMenu);
    }

    @DialogButton(id = "view_suspects", order = 2)
    public ActionButton.Builder getViewSuspectsButton() {
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        Component label = config.getViewSuspectsButton();

        if (!accessHelper.canViewSuspects(player, investigation)) {
            label = label.decorate(TextDecoration.OBFUSCATED);
        }

        return ActionButton.builder(label)
                .width(config.getViewSuspectsButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_suspects")
    public void handleViewSuspects(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // Check progress access
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        if (!accessHelper.canViewSuspects(player, investigation)) {
            int required = accessHelper.getRequiredProgress(InvestigationSection.SUSPECTS);
            accessHelper.getProgress(player, investigation).thenAccept(current -> {
                // Show locked feature dialog with an OK that reopens this detail menu
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    LockedFeatureNotificationDialog dialog = new LockedFeatureNotificationDialog(
                            InvestigationSection.SUSPECTS,
                            current,
                            required,
                            plugin.getLockedFeatureNotificationDialogConfig(),
                            p -> {
                                io.papermc.paper.dialog.Dialog d = DialogFactory.create(this);
                                if (d != null) {
                                    p.showDialog(d);
                                }
                            }
                    );

                    io.papermc.paper.dialog.Dialog d = DialogFactory.create(dialog);
                    if (d != null) {
                        player.showDialog(d);
                    }
                });
            });

            return;
        }

        Map<String, String> placeholders = investigation.getPlaceholders();
        InvestigationSuspectListMenuConfig suspectListConfig = new InvestigationSuspectListMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getInvestigationSuspectListMenuConfig(),
                placeholders
        );
        MurderInvestigationSuspectListMenu suspectListMenu = new MurderInvestigationSuspectListMenu(
                plugin,
                investigation,
                suspectListConfig,
                investigationManager,
                victimName,
                0,
                5
        );

        MenuNavigator.open(player, suspectListMenu);
    }

    @DialogButton(id = "view_attacks", order = 3)
    public ActionButton.Builder getViewAttacksButton() {
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        Component label = config.getViewAttacksButton();

        if (!accessHelper.canViewFightDetails(player, investigation)) {
            label = label.decorate(TextDecoration.OBFUSCATED);
        }

        return ActionButton.builder(label)
                .width(config.getViewAttacksButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_attacks")
    public void handleViewAttacks(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // Check progress access
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        if (!accessHelper.canViewFightDetails(player, investigation)) {
            int required = accessHelper.getRequiredProgress(InvestigationSection.FIGHT_DETAILS);
            accessHelper.getProgress(player, investigation).thenAccept(current -> {
                // Show locked feature dialog with an OK that reopens this detail menu
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    LockedFeatureNotificationDialog dialog = new LockedFeatureNotificationDialog(
                            InvestigationSection.FIGHT_DETAILS,
                            current,
                            required,
                            plugin.getLockedFeatureNotificationDialogConfig(),
                            p -> {
                                io.papermc.paper.dialog.Dialog d = DialogFactory.create(this);
                                if (d != null) {
                                    p.showDialog(d);
                                }
                            }
                    );

                    io.papermc.paper.dialog.Dialog d = DialogFactory.create(dialog);
                    if (d != null) {
                        player.showDialog(d);
                    }
                });
            });

            return;
        }

// Straight to the attack log. The incident screen this used to open held four facts,
        // three of which are now body lines here, and its only other content was this same button.
        // The log builds its own first page: its paging is its to know, not this screen's.
        AttackListMenu.open(player, plugin, investigation, investigation.getFight(),
                investigationManager);
    }

    @DialogButton(id = "view_crime_scene", order = 4)
    public ActionButton.Builder getViewCrimeSceneButton() {
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        Component label = config.getViewCrimeSceneButton();

        if (!accessHelper.canAccessCrimeScene(player, investigation)) {
            label = label.decorate(TextDecoration.OBFUSCATED);
        }

        return ActionButton.builder(label)
                .width(config.getViewCrimeSceneButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_crime_scene")
    public void handleViewCrimeScene(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // Check progress access
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        if (!accessHelper.canAccessCrimeScene(player, investigation)) {
            int required = accessHelper.getRequiredProgress(InvestigationSection.CRIME_SCENE);
            accessHelper.getProgress(player, investigation).thenAccept(current -> {
                // Show locked feature dialog with an OK that reopens this detail menu
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    LockedFeatureNotificationDialog dialog = new LockedFeatureNotificationDialog(
                            InvestigationSection.CRIME_SCENE,
                            current,
                            required,
                            plugin.getLockedFeatureNotificationDialogConfig(),
                            p -> {
                                io.papermc.paper.dialog.Dialog d = DialogFactory.create(this);
                                if (d != null) {
                                    p.showDialog(d);
                                }
                            }
                    );

                    io.papermc.paper.dialog.Dialog d = DialogFactory.create(dialog);
                    if (d != null) {
                        player.showDialog(d);
                    }
                });
            });

            return;
        }

        // Guidance, not a teleport: the Directions boss bar points the detective at the crime
        // location and they walk there themselves. Entering an active scene ends the guidance
        // (MurderCrimeSceneImp.managePlayerEntry stops it); an inactive scene has no entry
        // detection, so there the guidance ends by Directions' own arrival at the coordinates.
        Location crimeLocation = investigation.getCrimeLocation();
        try {
            plugin.getDirectionService().startGuidance(player, crimeLocation);
        } catch (IllegalStateException notReady) {
            // Direction service not initialized yet; no menu can realistically be open this early,
            // so the click simply does nothing rather than claiming a guidance that never started.
            return;
        }

        // The dialog closes on the click, so the chat line lands where the player can see it -
        // the same conclusion the other action buttons use. Without the Directions plugin the start
        // is a silent no-op, so the destination the service reports back is what says a boss bar is
        // really on screen. With none, the line gives the coordinates to walk to instead: the old
        // line claimed a teleport that never happened.
        if (crimeLocation.equals(plugin.getDirectionService().getGuidanceDestination(player))) {
            Messages.send(player, MessageKeys.INVESTIGATION_GUIDED_TO_SCENE);
        } else {
            Messages.send(player, MessageKeys.INVESTIGATION_SCENE_GUIDANCE_UNAVAILABLE,
                    Messages.value("x", String.valueOf(crimeLocation.getBlockX())),
                    Messages.value("y", String.valueOf(crimeLocation.getBlockY())),
                    Messages.value("z", String.valueOf(crimeLocation.getBlockZ())));
        }
    }

    /**
     * The my-steps button. Conditional: steps are personal to a case's detectives, so for anyone
     * else the method returns null and the button simply is not part of the dialog - the
     * return-null-to-hide contract from CLAUDE.md, unlike the locked sections which render
     * obfuscated because they exist for everyone.
     */
    @DialogButton(id = "view_steps", order = 5)
    public @Nullable ActionButton.Builder getViewStepsButton() {
        if (!investigation.isDetective(player.getUniqueId())) {
            return null;
        }

        return ActionButton.builder(config.getViewStepsButton())
                .width(config.getViewStepsButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_steps")
    public void handleViewSteps(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // Re-checked on click: the button was built when the dialog was, and the player can have
        // been dropped from the case while it sat on screen.
        if (!investigation.isDetective(player.getUniqueId())) {
            return;
        }

        InvestigationStepsMenu.open(player, plugin, investigation, investigationManager, victimName);
    }

    /**
     * Hands the case back to the reports queue.
     * <p>
     * Only a detective on an open case sees it: there is nothing to give up otherwise, and the
     * return-null-to-hide contract keeps a dead button off the screen rather than having it explain
     * itself into a chat box this dialog is covering.
     */
    @DialogButton(id = "drop_investigation", order = 7)
    public @Nullable ActionButton.Builder getDropInvestigationButton() {
        if (investigation.getStatus() != InvestigationStatus.OPEN
                || !investigation.isDetective(player.getUniqueId())) {
            return null;
        }

        return ActionButton.builder(config.getDropInvestigationButton())
                .width(config.getDropInvestigationButtonWidth())
                .tooltip(config.getDropInvestigationButtonTooltip());
    }

    @DialogButtonHandler(buttonId = "drop_investigation")
    public void handleDropInvestigation(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // Re-checked on click: the button was built when the dialog was, and the case can have been
        // taken away, solved or gone cold while it sat on screen.
        if (investigation.getStatus() != InvestigationStatus.OPEN
                || !investigation.isDetective(player.getUniqueId())) {
            return;
        }

        // The screen goes first: it is about a case that is no longer this detective's, and the
        // service says so in chat, which a dialog would cover.
        player.closeDialog();

        plugin.getInvestigationLifecycleService()
                .releaseToReported(investigation, "you dropped the case");
    }

    @DialogButton(id = "close_investigation", order = 6)
    public @Nullable ActionButton.Builder getCloseInvestigationButton() {
        // A case whose status forbids closing gets no button at all. The refusal used to go to
        // chat, which the open dialog covers, so the click looked like it did nothing. The status
        // is already shown on this screen, so the absence is explained where the player is looking.
        if (investigation.getStatus() != InvestigationStatus.SEARCHED) return null;

        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        Component label = config.getCloseInvestigationButton();

        if (!accessHelper.canSolveCase(player, investigation)) {
            label = label.decorate(TextDecoration.OBFUSCATED);
        }

        // The tooltip is where solving explains itself. It used to say all this in a confirmation
        // dialog after the click; saying it on hover means a detective reads it before deciding
        // rather than after, and one click does the thing the button is named for.
        return ActionButton.builder(label)
                .width(config.getCloseInvestigationButtonWidth())
                .tooltip(config.getCloseInvestigationButtonTooltip());
    }

    @DialogButtonHandler(buttonId = "close_investigation")
    public void handleCloseInvestigation(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // Check progress access
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        if (!accessHelper.canSolveCase(player, investigation)) {
            int required = accessHelper.getRequiredProgress(InvestigationSection.SOLVE_CASE);
            accessHelper.getProgress(player, investigation).thenAccept(current -> {
                LockedFeatureNotificationDialog dialog = new LockedFeatureNotificationDialog(
                        InvestigationSection.SOLVE_CASE,
                        current,
                        required,
                        plugin.getLockedFeatureNotificationDialogConfig(),
                        player1 -> {
                            io.papermc.paper.dialog.Dialog d = DialogFactory.create(this);
                            if (d != null) {
                                player1.showDialog(d);
                            }
                        }
                );

                io.papermc.paper.dialog.Dialog d = DialogFactory.create(dialog);
                if (d != null) {
                    player.showDialog(d);
                }
            });

            return;
        }

        // Only a searched, still-workable case can be solved: a COLD case keeps its detectives and
        // their mirrored progress, so without this it could be revived into SOLVED and hand out
        // wanted levels for an archived investigation.
        // Unreachable from the UI now that the button is hidden for these statuses; kept because a
        // dialog click arrives from the client and must not be trusted to have come from a button
        // we actually rendered.
        if (investigation.getStatus() != InvestigationStatus.SEARCHED) return;

        closeCase(player);

        // Solving ends this screen's subject, not the session: return to wherever the case was
        // opened from - the board rebuilds on the way back, so the case already reads as solved.
        // A case opened straight from a command is a lone root with nothing underneath, and back
        // there would just close the dialog - the detective lands on their case board instead.
        if (MenuNavigator.hasPrevious(player)) {
            MenuNavigator.back(player);
        } else {
            CaseBoardMenu.open(player, plugin);
        }
    }

    /**
     * Marks the case solved. Eligibility - the solve permission and the SEARCHED status - is
     * checked in the button handler, so reaching here means the detective has already been told
     * yes. What solving costs is on the button's tooltip, read before the click.
     */
    private void closeCase(@NotNull Player closingPlayer) {
        // setStatus persists through onMutate; an extra save here would duplicate the write.
        investigation.setStatus(InvestigationStatus.SOLVED);
        // Fired before the progress rows are deleted: the action bar reports the detective's
        // final progress on the case.
        InvestigationCelebration.celebrateSolved(plugin, closingPlayer, investigation, victimName);
        // A solved case has no live progress to track anymore; without this the sessions stay
        // RUNNING in the database and are restored forever (the admin status command already does it).
        plugin.getInvestigationProgressManager()
                .deleteAllProgressForInvestigation(investigation.getUniqueIdentifier());
        Messages.send(closingPlayer, MessageKeys.INVESTIGATION_CLOSED);
    }

    /**
     * The replay button. Conditional: only somebody who may watch this case's replay - see
     * {@link ReplayAccess} - gets it, so for anyone else the method returns null and the button
     * simply is not part of the dialog - the return-null-to-hide contract, since the feature does
     * not apply to this player at all. Same when the replay manager is not built yet: a button that
     * could only fail is not rendered.
     */
    @DialogButton(id = "replay", order = 8)
    public @Nullable ActionButton.Builder getReplayButton() {
        if (!ReplayAccess.mayWatch(player, investigation) || !plugin.isReplayManagerReady()) {
            return null;
        }

        return ActionButton.builder(config.getReplayButton())
                .width(config.getReplayButtonWidth());
    }

    @DialogButtonHandler(buttonId = "replay")
    public void handleReplay(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // Re-checked on click: the button was built when the dialog was, the permission and the
        // manager can both have changed while it sat on screen, and a click arrives from the
        // client - never trust it to have come from a button that was actually rendered.
        if (!ReplayAccess.mayWatch(player, investigation) || !plugin.isReplayManagerReady()) {
            return;
        }

        // The screen goes first: the manager reports preparing, started and every refusal into
        // chat, which an open dialog would cover.
        player.closeDialog();

        plugin.getReplayManager().startOrJoin(investigation, player);
    }

    @DialogButton(id = "back", order = 7)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // This used to build the investigation list, show it, and then call closeDialog() - which
        // closed the list it had just opened, so Back from a case dropped the player out of the UI
        // altogether. The trail knows what to return to and whether anything is there to return to.
        MenuNavigator.back(player);
    }

}