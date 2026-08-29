package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.ProcessingRoomConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Confirms starting the guide towards one processing room.
 * <p>
 * Confirming no longer teleports anybody: suspects are walked to the room, and what this dialog
 * starts is the compass action bar leading the officer there. Processing itself begins on arrival.
 */
@Dialog
public class ProcessingRoomConfirmMenu extends HomelandSecurityMenu<ProcessingRoomConfirmMenuConfig> {

    private final HomelandSecurity plugin;
    private final Player targetPlayer;
    private final Region targetRoom;

    public ProcessingRoomConfirmMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player targetPlayer,
            @NotNull Region targetRoom,
            @NotNull ProcessingRoomConfirmMenuConfig config
    ) {
        super(config);
        this.plugin = plugin;
        this.targetPlayer = targetPlayer;
        this.targetRoom = targetRoom;
    }

    public Component getTitle() {
        return config.title();
    }

    @DialogBody(id = "info_text", order = 1)
    public PlainMessageDialogBody getInfoText() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getInfoText(), config.getInfoTextWidth());
    }

    @DialogButton(id = "confirm", order = 2)
    public ActionButton.Builder getConfirmButton() {
        ActionButton.Builder builder = ActionButton.builder(config.getConfirmButton())
                .action(DialogAction.customClick((_, audience) -> {
                    if (audience instanceof Player player) {
                        plugin.getProcessingGuideManager().startGuide(player, targetRoom);
                    }
                }, ClickCallback.Options.builder().build()));

        int w = config.getConfirmButtonWidth();
        if (w >= 1 && w <= 1024) builder.width(w);
        return builder;
    }

    @DialogButton(id = "cancel", order = 3)
    public ActionButton.Builder getCancelButton() {
        ActionButton.Builder builder = ActionButton.builder(config.getCancelButton());
        int w = config.getCancelButtonWidth();
        if (w >= 1 && w <= 1024) builder.width(w);
        return builder;
    }
}