package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

@Dialog
public class JailConfirmMenu extends HomelandSecurityMenu<JailConfirmMenuConfig> {

    private final HomelandSecurity plugin;
    private final Player targetPlayer;
    private final Region targetJail;

    public JailConfirmMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player targetPlayer,
            @NotNull Region targetJail,
            @NotNull JailConfirmMenuConfig config) {
        super(config);
        this.plugin = plugin;
        this.targetPlayer = targetPlayer;
        this.targetJail = targetJail;
    }

    public Component getTitle() {
        return config.title();
    }

    @DialogBody(id = "info_text", order = 1)
    public PlainMessageDialogBody getInfoText() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getInfoText(), config.getInfoTextWidth());
    }

    @DialogButton(id = "send", order = 2)
    public ActionButton.Builder getSendButton() {
        ActionButton.Builder builder = ActionButton.builder(config.getSendToJailButton())
                .action(DialogAction.customClick((response, audience) -> {
                    if (audience instanceof Player) {
                        plugin.getJailingManager().jailPlayer(targetPlayer, targetJail);
                    }
                }, ClickCallback.Options.builder().build()));
        int w = config.getSendToJailButtonWidth();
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
