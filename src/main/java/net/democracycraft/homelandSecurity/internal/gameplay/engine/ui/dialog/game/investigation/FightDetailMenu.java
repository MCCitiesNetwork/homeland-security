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
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.AttackListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.FightMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Menu that displays detailed information about a fight.
 * Shows the timeline, attacks involved, and participants.
 */
@Dialog
public class FightDetailMenu extends HomelandSecurityMenu<FightMenuConfig> {

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    private final HomelandSecurity plugin;
    private final MurderInvestigation investigation;
    private final FightDto fight;
    private final InvestigationManager investigationManager;
    private final String victimName;

    public FightDetailMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull FightDto fight,
            @NotNull FightMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName
    ) {
        super(config);
        this.plugin = plugin;
        this.investigation = investigation;
        this.fight = fight;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
    }

    @DialogBody(id = "fight_id", order = 1)
    public PlainMessageDialogBody getFightIdBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getFightId(), config.getFightIdWidth());
    }

    @DialogBody(id = "fight_time", order = 2)
    public PlainMessageDialogBody getFightTimeBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getFightTime(), config.getFightTimeWidth());
    }

    @DialogBody(id = "attack_count", order = 3)
    public PlainMessageDialogBody getAttackCountBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getAttackCount(), config.getAttackCountWidth());
    }

    @DialogBody(id = "involved_players", order = 4)
    public PlainMessageDialogBody getInvolvedPlayersBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getInvolvedPlayers(), config.getInvolvedPlayersWidth());
    }

    @DialogButton(id = "view_attacks", order = 1)
    public ActionButton.Builder getViewAttacksButton() {
        return ActionButton.builder(config.getViewAttacksButton())
                .width(config.getViewAttacksButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_attacks")
    public void handleViewAttacks(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        Map<String, String> placeholders = createAttackListPlaceholders();
        AttackListMenuConfig configWithPlaceholders = new AttackListMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getAttackListMenuConfig(),
                placeholders
        );

        AttackListMenu attackListMenu = new AttackListMenu(
                plugin,
                investigation,
                fight,
                configWithPlaceholders,
                investigationManager,
                victimName,
                0,
                configWithPlaceholders.getItemsPerPage()
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(attackListMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "back", order = 2)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%victim_name%", victimName);
        MurderInvestigationMenuConfig configWithPlaceholders = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );

        MurderInvestigationMenu detailMenu = new MurderInvestigationMenu(
                plugin,
                investigation,
                configWithPlaceholders,
                investigationManager,
                victimName,
                player
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    private Map<String, String> createAttackListPlaceholders() {
        int itemsPerPage = plugin.getInvestigationMenuConfigProvider().getAttackListMenuConfig().getItemsPerPage();
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%fight_id%", fight.getFightUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%attack_count%", String.valueOf(fight.getAttacks().size()));
        placeholders.put("%current_page%", "1");
        placeholders.put("%total_pages%", String.valueOf(Math.max(1, (int) Math.ceil(fight.getAttacks().size() / (double) itemsPerPage))));
        placeholders.put("%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        return placeholders;
    }

    /**
     * Creates placeholders for the fight detail menu.
     * @param investigation The murder investigation
     * @param fight The fight DTO
     * @return Map of placeholder key to value
     */
    public static Map<String, String> createPlaceholders(@NotNull MurderInvestigation investigation, @NotNull FightDto fight) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%fight_id%", fight.getFightUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%fight_time%", DATE_FORMAT.format(new Date(fight.getFightStart().toEpochMilliUtc())));
        placeholders.put("%attack_count%", String.valueOf(fight.getAttacks().size()));
        placeholders.put("%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));

        // Build list of involved players
        StringBuilder involvedPlayers = new StringBuilder();
        for (var attack : fight.getAttacks()) {
            String victimId = attack.getVictimUniqueIdentifier().toString().substring(0, 8);
            if (!involvedPlayers.toString().contains(victimId)) {
                if (!involvedPlayers.isEmpty()) involvedPlayers.append(", ");
                involvedPlayers.append(victimId);
            }
        }
        placeholders.put("%involved_players%", involvedPlayers.toString());

        return placeholders;
    }
}
