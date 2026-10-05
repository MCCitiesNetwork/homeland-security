package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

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
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailHistoryMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

@Dialog
public class CriminalRecordMenu extends HomelandSecurityMenu<CriminalRecordMenuConfig> {

    private final CriminalRecord criminalRecord;
    private final String playerName;
    private final HomelandSecurity plugin;

    public CriminalRecordMenu(
            @NotNull CriminalRecord criminalRecord,
            @NotNull CriminalRecordMenuConfig config,
            @NotNull String playerName,
            @NotNull HomelandSecurity plugin) {
        super(config);
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.plugin = plugin;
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

    @DialogBody(id = "outstanding_debt", order = 5)
    public PlainMessageDialogBody getOutstandingDebtBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getOutstandingDebtLabel(), config.getOutstandingDebtLabelWidth());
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
            Messages.send(player, MessageKeys.RECORD_NO_COMPLETED_INVESTIGATIONS, Messages.value("player", playerName));
            return;
        }

        openInvestigationsRecordListMenu(player, investigations);
    }

    private void openInvestigationsRecordListMenu(
            @NotNull Player player,
            @NotNull Collection<Investigation<?, ?>> investigations
    ) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%current_page%", "1");
        placeholders.put("%total_pages%", String.valueOf(Math.max(1, (int) Math.ceil(investigations.size() / 5.0)))); // 5 per page
        placeholders.put("%investigation_count%", String.valueOf(investigations.size()));

        RecordInvestigationListMenuConfig listConfig = new RecordInvestigationListMenuConfig(
                plugin.getRecordInvestigationListMenuConfig(),
                placeholders
        );
        RecordInvestigationListMenu listMenu = new RecordInvestigationListMenu(
                criminalRecord,
                RecordInvestigationListMenu.RecordType.CRIMINAL,
                listConfig,
                playerName,
                investigations,
                plugin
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

        WantedLevelHistoryMenu.open(player, plugin, criminalRecord, playerName, 0);
    }

    @DialogButton(id = "view_jail_history", order = 3)
    public ActionButton.Builder getViewJailHistoryButton() {
        return ActionButton.builder(Component.text("View Jail History", NamedTextColor.GOLD)).width(150);
    }

    @DialogButtonHandler(buttonId = "view_jail_history")
    public void handleViewJailHistory(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        JailHistoryMenu.open(player, plugin, criminalRecord, playerName, 0);
    }

    @DialogButton(id = "close", order = 4)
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
