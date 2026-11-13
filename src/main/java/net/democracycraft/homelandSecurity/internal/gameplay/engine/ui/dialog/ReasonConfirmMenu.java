package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ReasonSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * A confirmation that asks why before it acts: the subclass's details, a reason box, one action
 * button, and Cancel in the exit slot.
 * <p>
 * A blank reason shows the screen again with a red line at the top saying a reason is needed.
 *
 * @param <C> the screen's text, whose settings carry the reason box's label, length and refusal
 */
public abstract class ReasonConfirmMenu<C extends ScreenText<? extends ReasonSettings>> extends ConfirmScreen {

    /** The key the reason box answers under. */
    private static final String REASON_INPUT = "void_reason";

    protected final @NotNull C text;

    /**
     * @param text the screen's text, with its placeholders bound
     */
    protected ReasonConfirmMenu(@NotNull HomelandSecurity plugin, @NotNull C text) {
        super(plugin);
        this.text = text;
    }

    /**
     * Carries out the action with the reason typed, trimmed and not blank. Completes as
     * {@link ConfirmScreen#act} does.
     */
    protected abstract @NotNull CompletableFuture<@Nullable Outcome> actWithReason(
            @NotNull Player player, @NotNull String reason);

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected final @NotNull ButtonRole role() {
        return ButtonRole.IRREVERSIBLE;
    }

    @Override
    protected final @NotNull Component confirmLabel() {
        return text.text(text.settings().confirmLabel());
    }

    @Override
    protected final @NotNull List<? extends @Nullable DialogInput> inputs(@NotNull DialogStyle style) {
        ReasonSettings settings = text.settings();
        return List.of(MenuDialogs.textBox(style, REASON_INPUT,
                text.text(settings.reasonInputLabelMiniMessage()), "", settings.reasonInputMaxLength()));
    }

    @Override
    protected final @NotNull CompletableFuture<@Nullable Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response) {
        String reason = MenuDialogs.typed(response, REASON_INPUT);
        if (reason.isEmpty()) {
            return Outcome.refused(StatusLine.error(text.text(text.settings().missingReasonMiniMessage()))).now();
        }
        return actWithReason(player, reason);
    }
}
