package com.minecraftcitiesnetwork.homelandsecurity.dialog;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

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
    private static final @NotNull String REASON_INPUT = "void_reason";

    protected final @NotNull C text;

    /**
     * @param text the screen's text, with its placeholders bound
     */
    protected ReasonConfirmMenu(@NotNull DialogHost plugin, @NotNull C text) {
        super(plugin);
        this.text = text;
    }

    /**
     * Carries out the action with the reason typed, trimmed and not blank. Completes as
     * {@link ConfirmScreen#act} does.
     */
    protected abstract @NotNull CompletableFuture<Outcome> actWithReason(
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
    protected final @NotNull List<? extends DialogInput> inputs(@NotNull DialogStyle style) {
        ReasonSettings settings = text.settings();
        return List.of(MenuDialogs.textBox(style, REASON_INPUT,
                text.text(settings.reasonInputLabelMiniMessage()), "", settings.reasonInputMaxLength()));
    }

    @Override
    protected final @NotNull CompletableFuture<Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response) {
        String reason = MenuDialogs.typed(response, REASON_INPUT, text.settings().reasonInputMaxLength());
        if (reason.isEmpty()) {
            return Outcome.refused(StatusLine.error(text.text(text.settings().missingReasonMiniMessage()))).now();
        }
        return actWithReason(player, reason);
    }
}
