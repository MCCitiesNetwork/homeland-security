package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailSentenceMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Read-only dialog showing a prisoner's active sentence: whether the clock is running, the time
 * remaining, and the sentencing facts.
 * <p>
 * Values are read at construction — the dialog framework has no in-place refresh, so reopening
 * the menu re-reads the (live) remaining time. The menu mutates nothing.
 */
@Dialog
public class JailSentenceMenu extends HomelandSecurityMenu<JailSentenceMenuConfig> {

    /**
     * The sentence clock's state at the moment the menu was opened.
     */
    public enum SentenceState {
        SERVING,
        PAUSED,
        FUGITIVE
    }

    private final @NotNull SentenceState state;

    public JailSentenceMenu(@NotNull JailSentenceMenuConfig config, @NotNull SentenceState state) {
        super(config);
        this.state = state;
    }

    public Component getTitle() {
        return config.title();
    }

    @DialogBody(id = "status_line", order = 1)
    public io.papermc.paper.registry.data.dialog.body.DialogBody getStatusLine() {
        Component status = switch (state) {
            case SERVING -> config.getStatusServing();
            case PAUSED -> config.getStatusPaused();
            case FUGITIVE -> config.getStatusFugitive();
        };
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(status, bodyWidth());
    }

    @DialogBody(id = "remaining_line", order = 2)
    public io.papermc.paper.registry.data.dialog.body.DialogBody getRemainingLine() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getRemainingLine(), bodyWidth());
    }

    @DialogBody(id = "info_line", order = 3)
    public io.papermc.paper.registry.data.dialog.body.DialogBody getInfoLine() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getInfoLine(), bodyWidth());
    }

    @DialogButton(id = "close", order = 1)
    public ActionButton.Builder getCloseButton() {
        ActionButton.Builder builder = ActionButton.builder(config.getCloseButton());
        int width = config.getCloseButtonWidth();
        if (width >= 1 && width <= 1024) {
            builder.width(width);
        }
        return builder;
    }

    private int bodyWidth() {
        int width = config.getBodyWidth();
        return (width >= 1 && width <= 1024) ? width : 200;
    }
}
