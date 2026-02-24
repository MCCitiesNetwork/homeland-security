package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.api.gameplay.record.PoliceRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PoliceRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

@Dialog
public class PoliceRecordMenu extends HomelandSecurityMenu<PoliceRecordMenuConfig> {

    private final PoliceRecord policeRecord;
    private final String playerName;

    public PoliceRecordMenu(@NotNull PoliceRecord policeRecord, @NotNull PoliceRecordMenuConfig config, @NotNull String playerName) {
        super(config);
        this.policeRecord = policeRecord;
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

    @DialogBody(id = "completed_investigations", order = 3)
    public PlainMessageDialogBody getCompletedInvestigationsBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getCompletedInvestigationsLabel(), config.getCompletedInvestigationsLabelWidth());
    }

    @DialogButton(id = "view_investigations", order = 1)
    public ActionButton.Builder getViewInvestigationsButton() {
        return ActionButton.builder(config.getViewInvestigationsButton()).width(config.getViewInvestigationsButtonWidth());
    }

    @DialogButtonHandler(buttonId = "view_investigations")
    public void handleViewInvestigations(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        var investigations = policeRecord.getCompletedInvestigations();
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
                policeRecord,
                RecordInvestigationListMenu.RecordType.POLICE,
                listConfig,
                playerName,
                investigations
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(listMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "close", order = 2)
    public ActionButton.Builder getCloseButton() {
        return ActionButton.builder(config.getCloseButton()).width(config.getCloseButtonWidth());
    }

    @DialogButtonHandler(buttonId = "close")
    public void handleClose(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        player.closeInventory();
    }

    public @NotNull PoliceRecord getPoliceRecord() { return policeRecord; }
    public @NotNull String getPlayerName() { return playerName; }
}
