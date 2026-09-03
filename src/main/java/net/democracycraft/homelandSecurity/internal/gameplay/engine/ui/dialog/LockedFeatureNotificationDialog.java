package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog.LockedFeatureNotificationDialogConfig;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.function.Consumer;

@Dialog
public class LockedFeatureNotificationDialog extends HomelandSecurityMenu<LockedFeatureNotificationDialogConfig> {

    private final InvestigationSection section;
    private final int currentProgress;
    private final int requiredProgress;
    private final @Nullable Consumer<Player> onOk;

    public LockedFeatureNotificationDialog(
            @NotNull InvestigationSection section,
            int currentProgress,
            int requiredProgress,
            @NotNull LockedFeatureNotificationDialogConfig config,
            @Nullable Consumer<Player> onOk
    ) {
        super(config);
        this.section = section;
        this.currentProgress = currentProgress;
        this.requiredProgress = requiredProgress;
        this.onOk = onOk;
    }

    @DialogBody(id = "body", order = 2)
    public io.papermc.paper.registry.data.dialog.body.DialogBody body() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getBodyText(
                        Map.of(
                                "%current-progress%",
                                String.valueOf(currentProgress),
                                "%required-progress%",
                                String.valueOf(requiredProgress),
                                "%section%",
                                DisplayValues.section(section)
                        )
                )
        );
    }

    @DialogButton(id = "ok", order = 10)
    public ActionButton.Builder okButton() {
        return ActionButton.builder(config.getOkButton())
                .width(config.getOkButtonWidth());
    }

    @DialogButtonHandler(buttonId = "ok")
    public void handleOk(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        // Execute the callback if one was provided (e.g., reopen previous dialog)
        if (onOk != null) {
            onOk.accept(player);
        }
    }
}


