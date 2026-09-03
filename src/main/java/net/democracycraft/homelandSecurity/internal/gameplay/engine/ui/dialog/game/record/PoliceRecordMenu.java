package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import com.nexomc.nexo.glyphs.SpriteAnimatedGlyph;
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
import net.democracycraft.homelandSecurity.api.gameplay.record.PoliceRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PoliceRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

@Dialog
public class PoliceRecordMenu extends HomelandSecurityMenu<PoliceRecordMenuConfig> {

    private final PoliceRecord policeRecord;
    private final String playerName;
    private final HomelandSecurity plugin;

    public PoliceRecordMenu(
            @NotNull PoliceRecord policeRecord,
            @NotNull PoliceRecordMenuConfig config,
            @NotNull String playerName,
            @NotNull HomelandSecurity plugin
    ) {
        super(config);
        this.policeRecord = policeRecord;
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
        placeholders.put("%total_pages%", String.valueOf(Math.max(1, (int) Math.ceil(investigations.size() / 5.0))));
        placeholders.put("%investigation_count%", String.valueOf(investigations.size()));

        RecordInvestigationListMenuConfig listConfig = new RecordInvestigationListMenuConfig(
                plugin.getRecordInvestigationListMenuConfig(),
                placeholders
        );
        RecordInvestigationListMenu listMenu = new RecordInvestigationListMenu(
                policeRecord,
                RecordInvestigationListMenu.RecordType.POLICE,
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
