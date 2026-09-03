package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.ClaimCaseConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Confirms claiming a case.
 * <p>
 * Reached by sneaking and right-clicking a body whose case nobody has claimed. Claiming is a
 * commitment rather than a glance - it puts the case against this detective's workload limit and
 * hands them the scene - so the body offers it and lets them decide, rather than the crouch
 * silently signing them up.
 * <p>
 * The eligibility checks stay with the caller: this dialog only asks, and runs the callback it was
 * given. That callback re-checks, because the case can be taken by somebody else while this sits
 * on screen and a click arrives from the client.
 */
@Dialog
public class ClaimCaseConfirmMenu extends HomelandSecurityMenu<ClaimCaseConfirmMenuConfig> {

    private final @NotNull Consumer<Player> onConfirm;
    private final @Nullable Consumer<Player> onCancel;

    public ClaimCaseConfirmMenu(
            @NotNull ClaimCaseConfirmMenuConfig config,
            @NotNull Consumer<Player> onConfirm,
            @Nullable Consumer<Player> onCancel
    ) {
        super(config);
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
    }

    public Component getTitle() {
        return config.title();
    }

    @DialogBody(id = "info_text", order = 1)
    public PlainMessageDialogBody getInfoText() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getInfoText(), config.getInfoTextWidth());
    }

    @DialogButton(id = "confirm", order = 2)
    public ActionButton.Builder getConfirmButton() {
        return ActionButton.builder(config.getConfirmButton())
                .width(config.getConfirmButtonWidth())
                .action(DialogAction.customClick((_, audience) -> {
                    if (audience instanceof Player player) {
                        onConfirm.accept(player);
                    }
                }, ClickCallback.Options.builder().build()));
    }

    @DialogButton(id = "cancel", order = 3)
    public ActionButton.Builder getCancelButton() {
        return ActionButton.builder(config.getCancelButton())
                .width(config.getCancelButtonWidth())
                .action(DialogAction.customClick((_, audience) -> {
                    if (onCancel != null && audience instanceof Player player) {
                        onCancel.accept(player);
                    }
                }, ClickCallback.Options.builder().build()));
    }
}
