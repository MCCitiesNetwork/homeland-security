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
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationAccessHelper;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.LockedFeatureNotificationDialog;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.InvestigationCelebration;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Menu that displays detailed information about a murder investigation.
 * Extends InvestigationDetailMenu with murder-specific fields like fight details and death cause.
 */
@Dialog
public class MurderInvestigationMenu extends InvestigationMenu<MurderInvestigation, MurderInvestigationMenuConfig> {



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

    @DialogBody(id = "fight_info", order = 6)
    public PlainMessageDialogBody getFightInfo() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getFightInfo(), config.getFightInfoWidth());
    }

    @DialogBody(id = "death_cause", order = 7)
    public PlainMessageDialogBody getDeathCause() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getDeathCause(), config.getDeathCauseWidth());
    }

    @DialogBody(id = "self_defence", order = 8)
    public PlainMessageDialogBody getSelfDefence() {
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

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(clueListMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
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

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(suspectListMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "view_fight", order = 3)
    public ActionButton.Builder getViewFightButton() {
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        Component label = config.getViewFightButton();

        if (!accessHelper.canViewFightDetails(player, investigation)) {
            label = label.decorate(TextDecoration.OBFUSCATED);
        }

        return ActionButton.builder(label)
                .width(config.getViewFightButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_fight")
    public void handleViewFight(@NotNull DialogContext context) {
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

        FightDto fight = investigation.getFight();

        FightMenuConfig fightConfig = new FightMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getFightDetailMenuConfig(),
                fight.getPlaceHolders()
        );

        FightDetailMenu fightMenu = new FightDetailMenu(
                plugin,
                investigation,
                fight,
                fightConfig,
                investigationManager,
                victimName
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(fightMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "view_victim", order = 4)
    public ActionButton.Builder getViewVictimButton() {
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        Component label = config.getViewVictimButton();

        if (!accessHelper.canViewVictimDetails(player, investigation)) {
            label = label.decorate(TextDecoration.OBFUSCATED);
        }

        return ActionButton.builder(label)
                .width(config.getViewVictimButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_victim")
    public void handleViewVictim(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;

        // Check progress access
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        if (!accessHelper.canViewVictimDetails(player, investigation)) {
            int required = accessHelper.getRequiredProgress(InvestigationSection.VICTIM_DETAILS);
            accessHelper.getProgress(player, investigation).thenAccept(current -> {
                // Show locked feature dialog with an OK that reopens this detail menu
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    LockedFeatureNotificationDialog dialog = new LockedFeatureNotificationDialog(
                            InvestigationSection.VICTIM_DETAILS,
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

        // victimName is already resolved at menu construction time, no need for another MojangService lookup
        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%victim_name%", victimName);
        placeholders.put("%crime_location%", formatCrimeLocation());

        VictimDetailMenuConfig victimConfig = new VictimDetailMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getVictimDetailMenuConfig(),
                placeholders
        );

        VictimDetailMenu victimMenu = new VictimDetailMenu(
                victimConfig,
                plugin,
                investigation,
                investigationManager,
                victimName
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(victimMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    /**
     * Renders the crime scene coordinates as a single value, since the investigation only exposes
     * the world and the three axes separately.
     *
     * @return the crime location formatted as world x, y, z
     */
    private @NotNull String formatCrimeLocation() {
        Location location = investigation.getCrimeLocation();
        String worldName = location.getWorld() != null ? location.getWorld().getName() : "unknown";
        return worldName + " " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    @DialogButton(id = "view_crime_scene", order = 5)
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

        player.teleport(investigation.getCrimeLocation());
        player.sendMessage(Component.text("Teleported to crime scene."));
    }

    /**
     * The my-steps button. Conditional: steps are personal to a case's detectives, so for anyone
     * else the method returns null and the button simply is not part of the dialog - the
     * return-null-to-hide contract from CLAUDE.md, unlike the locked sections which render
     * obfuscated because they exist for everyone.
     */
    @DialogButton(id = "view_steps", order = 6)
    public ActionButton.Builder getViewStepsButton() {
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

    @DialogButton(id = "close_investigation", order = 7)
    public ActionButton.Builder getCloseInvestigationButton() {
        InvestigationAccessHelper accessHelper = plugin.getInvestigationAccessHelper();
        Component label = config.getCloseInvestigationButton();

        if (!accessHelper.canSolveCase(player, investigation)) {
            label = label.decorate(TextDecoration.OBFUSCATED);
        }

        return ActionButton.builder(label)
                .width(config.getCloseInvestigationButtonWidth());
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
        if (investigation.getStatus() != InvestigationStatus.SEARCHED) {
            player.sendMessage(Component.text("This investigation cannot be closed from its current state: "
                    + investigation.getStatus().name()).color(NamedTextColor.RED));
            return;
        }

        // setStatus persists through onMutate; an extra save here would duplicate the write.
        investigation.setStatus(InvestigationStatus.SOLVED);
        // Fired before the progress rows are deleted: the action bar reports the detective's
        // final progress on the case.
        InvestigationCelebration.celebrateSolved(plugin, player, investigation, victimName);
        // A solved case has no live progress to track anymore; without this the sessions stay
        // RUNNING in the database and are restored forever (the admin status command already does it).
        plugin.getInvestigationProgressManager()
                .deleteAllProgressForInvestigation(investigation.getUniqueIdentifier());
        player.sendMessage(Component.text("Investigation closed successfully.").color(NamedTextColor.GREEN));
    }

    @DialogButton(id = "back", order = 8)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;
        var investigationList = new InvestigationListMenu(
                plugin,
                investigationManager,
                new InvestigationListMenuConfig(plugin.getInvestigationMenuConfigProvider().getInvestigationListMenuConfig(), Map.of()),
                player
        );

        var dialog = DialogFactory.create(investigationList);
        if (dialog != null) {
            player.showDialog(dialog);
        }
        player.closeDialog();
    }

}