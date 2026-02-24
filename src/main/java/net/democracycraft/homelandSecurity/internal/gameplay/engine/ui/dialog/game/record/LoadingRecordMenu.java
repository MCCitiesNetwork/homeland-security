package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;

@Dialog
public class LoadingRecordMenu extends HomelandSecurityMenu<LoadingRecordMenu.LoadingConfig> {

    public LoadingRecordMenu() {
        super(new LoadingConfig());
    }

    @DialogBody(id = "loading_message", order = 1)
    public PlainMessageDialogBody getLoadingMessage() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                Component.text("Loading player record...").color(NamedTextColor.YELLOW), 200);
    }

    public static class LoadingConfig implements DialogConfig {
        @Override
        public @NotNull Component title() {
            return Component.text("Loading...").color(NamedTextColor.GOLD);
        }
    }
}
