package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog.NoticeDialogConfig;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Reports the outcome of an action to a player who is still inside a menu.
 * <p>
 * A dialog covers the chat box. An outcome sent to chat from a button handler is therefore
 * delivered to a player who cannot read it, and the click reads as a dead button - the same
 * failure the button contract in CLAUDE.md exists to prevent, arriving one step later. A notice
 * puts the outcome where the player is already looking.
 * <p>
 * Dismissing it runs {@code onDismiss}, which is how a notice hands the player back to the menu
 * they came from rather than dropping them into the world.
 */
@Dialog
public class NoticeDialog extends HomelandSecurityMenu<NoticeDialogConfig> {

    private final @NotNull Component message;
    private final @Nullable Consumer<Player> onDismiss;

    public NoticeDialog(
            @NotNull NoticeDialogConfig config,
            @NotNull Component title,
            @NotNull Component message,
            @Nullable Consumer<Player> onDismiss
    ) {
        super(config.titled(title));
        this.message = message;
        this.onDismiss = onDismiss;
    }

    /**
     * Shows a notice, falling back to chat only if the dialog cannot be built at all.
     */
    public static void show(
            @NotNull Player player,
            @NotNull NoticeDialogConfig config,
            @NotNull Component title,
            @NotNull Component message,
            @Nullable Consumer<Player> onDismiss
    ) {
        io.papermc.paper.dialog.Dialog dialog =
                DialogFactory.create(new NoticeDialog(config, title, message, onDismiss));
        if (dialog == null) {
            player.sendMessage(message);
            return;
        }
        player.showDialog(dialog);
    }

    @net.democracycraft.democracyLib.api.dialog.DialogBody(id = "message", order = 1)
    public DialogBody messageBody() {
        return DialogBody.plainMessage(message);
    }

    @DialogButton(id = "ok", order = 10)
    public ActionButton.Builder okButton() {
        return ActionButton.builder(config.getOkButton()).width(config.getOkButtonWidth());
    }

    @DialogButtonHandler(buttonId = "ok")
    public void handleOk(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) {
            return;
        }
        if (onDismiss != null) {
            onDismiss.accept(player);
        }
    }
}
