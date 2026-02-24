package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedLevelHistoryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

@Dialog
public class CriminalRecordMenu extends HomelandSecurityMenu<CriminalRecordMenuConfig> {

    private final CriminalRecord criminalRecord;
    private final String playerName;

    public CriminalRecordMenu(@NotNull CriminalRecord criminalRecord, @NotNull CriminalRecordMenuConfig config, @NotNull String playerName) {
        super(config);
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
    }

    @DialogBody(id = "player_name", order = 1)
    public PlainMessageDialogBody getPlayerNameBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getPlayerName(), config.getPlayerNameWidth());
    }

    @DialogBody(id = "created_at", order = 2)
    public PlainMessageDialogBody getCreatedAtBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getCreatedAt(), config.getCreatedAtWidth());
    }

    @DialogBody(id = "wanted_level", order = 3)
    public PlainMessageDialogBody getWantedLevelBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getWantedLevelLabel(), config.getWantedLevelLabelWidth());
    }

    @DialogBody(id = "involved_investigations", order = 4)
    public PlainMessageDialogBody getInvolvedInvestigationsBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getInvolvedInvestigationsLabel(), config.getInvolvedInvestigationsLabelWidth());
    }

    @DialogButton(id = "view_investigations", order = 1)
    public ActionButton.Builder getViewInvestigationsButton() {
        return ActionButton.builder(config.getViewInvestigationsButton()).width(config.getViewInvestigationsButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_investigations")
    public void handleViewInvestigations(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        var investigations = criminalRecord.getInvolvedInvestigations();
        if (investigations.isEmpty()) {
            player.sendMessage(Component.text("No completed investigations found for " + playerName).color(NamedTextColor.GRAY));
            return;
        }

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%current_page%", "1");
        placeholders.put("%total_pages%", String.valueOf(Math.max(1, (int) Math.ceil(investigations.size() / 5.0))));
        placeholders.put("%investigation_count%", String.valueOf(investigations.size()));

        RecordInvestigationListMenuConfig listConfig = RecordInvestigationListMenuConfig.createTestConfig();
        RecordInvestigationListMenu listMenu = new RecordInvestigationListMenu(
                criminalRecord,
                RecordInvestigationListMenu.RecordType.CRIMINAL,
                listConfig,
                playerName,
                investigations
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(listMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "view_wanted_history", order = 2)
    public ActionButton.Builder getViewWantedHistoryButton() {
        return ActionButton.builder(Component.text("View Wanted History", NamedTextColor.GOLD)).width(150);
    }

    @DialogButtonHandler(buttonId = "view_wanted_history")
    public void handleViewWantedHistory(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%current_page%", "1");
        placeholders.put("%total_pages%", String.valueOf(Math.max(1, (int) Math.ceil(criminalRecord.getWantedLevelHistory().size() / 5.0))));

        WantedLevelHistoryMenuConfig historyConfig = WantedLevelHistoryMenuConfig.createTestConfig();

        WantedLevelHistoryMenu historyMenu = new WantedLevelHistoryMenu(criminalRecord, historyConfig, playerName);
        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(historyMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "close", order = 3)
    public ActionButton.Builder getCloseButton() {
        return ActionButton.builder(config.getCloseButton()).width(config.getCloseButtonWidth());
    }

    @DialogButtonHandler(buttonId = "close")
    public void handleClose(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        player.closeInventory();
    }

    public @NotNull CriminalRecord getCriminalRecord() { return criminalRecord; }
    public @NotNull String getPlayerName() { return playerName; }
}
