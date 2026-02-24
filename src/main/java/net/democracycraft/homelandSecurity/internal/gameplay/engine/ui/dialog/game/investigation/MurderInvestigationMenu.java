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
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.FightMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationClueListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationSuspectListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Menu that displays detailed information about a murder investigation.
 * Extends InvestigationDetailMenu with murder-specific fields like fight details and death cause.
 */
@Dialog
public class MurderInvestigationMenu extends InvestigationMenu<MurderInvestigation, MurderInvestigationMenuConfig> {

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    private final HomelandSecurity plugin;
    private final InvestigationManager investigationManager;
    private final String victimName;

    public MurderInvestigationMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull MurderInvestigationMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName) {
        super(investigation, config);
        this.plugin = plugin;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
    }

    /**
     * @return the resolved victim name for this menu
     */
    public @NotNull String getVictimName() {
        return victimName;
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
        return ActionButton.builder(config.getViewCluesButton())
                .width(config.getViewCluesButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_clues")
    public void handleViewClues(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        Map<String, String> placeholders = createPlaceholders(investigation, victimName);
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
        return ActionButton.builder(config.getViewSuspectsButton())
                .width(config.getViewSuspectsButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_suspects")
    public void handleViewSuspects(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        Map<String, String> placeholders = createPlaceholders(investigation, victimName);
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
        return ActionButton.builder(config.getViewFightButton())
                .width(config.getViewFightButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_fight")
    public void handleViewFight(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        FightDto fight = investigation.getFight();
        Map<String, String> placeholders = createFightPlaceholders(fight);

        FightMenuConfig fightConfig = FightMenuConfig.createTestConfig();
        FightMenuConfig configWithPlaceholders = new FightMenuConfig(
                fightConfig.getMenuTitleMiniMessage(),
                fightConfig.getMenuTitleWidth(),
                fightConfig.getFightIdMiniMessage(),
                fightConfig.getFightIdWidth(),
                fightConfig.getFightTimeMiniMessage(),
                fightConfig.getFightTimeWidth(),
                fightConfig.getAttackCountMiniMessage(),
                fightConfig.getAttackCountWidth(),
                fightConfig.getInvolvedPlayersMiniMessage(),
                fightConfig.getInvolvedPlayersWidth(),
                fightConfig.getViewAttacksButtonMiniMessage(),
                fightConfig.getViewAttacksButtonWidth(),
                fightConfig.getBackButtonMiniMessage(),
                fightConfig.getBackButtonWidth(),
                placeholders
        );

        FightDetailMenu fightMenu = new FightDetailMenu(
                plugin,
                investigation,
                fight,
                configWithPlaceholders,
                investigationManager,
                victimName
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(fightMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "view_crime_scene", order = 4)
    public ActionButton.Builder getViewCrimeSceneButton() {
        return ActionButton.builder(config.getViewCrimeSceneButton())
                .width(config.getViewCrimeSceneButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_crime_scene")
    public void handleViewCrimeScene(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        player.teleport(investigation.getCrimeLocation());
        player.sendMessage(Component.text("Teleported to crime scene."));
    }

    @DialogButton(id = "back", order = 5)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        // Navigate back to investigation list
        player.closeInventory();
    }

    private @NotNull Map<String, String> createFightPlaceholders(@NotNull FightDto fight) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%fight_id%", fight.getFightUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%fight_start%", DATE_FORMAT.format(new Date(fight.getFightStart().toEpochMilliUtc())));
        placeholders.put("%fight_end%", DATE_FORMAT.format(new Date(fight.getFightEnd().toEpochMilliUtc())));
        placeholders.put("%attack_count%", String.valueOf(fight.getAttacks().size()));
        placeholders.put("%involved_players%", String.valueOf(fight.getInvolvedPlayers().size()));
        placeholders.put("%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        return placeholders;
    }

    /**
     * Creates placeholders for a murder investigation with resolved victim name.
     *
     * @param investigation the murder investigation
     * @param victimName the resolved victim name (not UUID)
     * @return placeholders map
     */
    public static @NotNull Map<String, String> createPlaceholders(@NotNull MurderInvestigation investigation, @NotNull String victimName) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        placeholders.put("%investigation_status%", investigation.getStatus().name());
        placeholders.put("%clue_count%", String.valueOf(investigation.getClues().size()));
        placeholders.put("%suspect_count%", String.valueOf(investigation.getPerpetrators().size()));
        placeholders.put("%victim_name%", victimName);
        placeholders.put("%death_cause%", investigation.getVictim().getDeathCause().name());
        FightDto fight = investigation.getFight();
        placeholders.put("%fight_id%", fight.getFightUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%attack_count%", String.valueOf(fight.getAttacks().size()));
        placeholders.put("%self_defence%", String.valueOf(investigation.isSelfDefence()));

        return placeholders;
    }
}
