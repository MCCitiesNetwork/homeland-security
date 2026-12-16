package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

/**
 * The click handlers of one dialog, shared by all of its buttons.
 * <p>
 * Each button's click callback reaches its handler only through here, and the first click on any
 * of them lets go of every handler. A handler captures its whole menu - the plugin, result lists,
 * attack lists - and Adventure keeps every callback until its lifetime runs out. The dialog closes
 * after any click, so once one button is clicked its siblings can never be, and without this each
 * would keep its menu alive for the rest of that lifetime. A stale second click does nothing.
 * <p>
 * A click from anything but a player is dropped here, before it reaches a handler or lets go of one.
 */
final class ClickHandlers {

    private final @NotNull Logger logger;
    private final @NotNull AtomicReference<List<ClickHandler>> handlers = new AtomicReference<>(new ArrayList<>());

    ClickHandlers(@NotNull Logger logger) {
        this.logger = logger;
    }

    /**
     * The callback for a button that runs {@code handler}. It holds this object and an index,
     * never the handler itself.
     */
    @NotNull DialogActionCallback callbackFor(@NotNull ClickHandler handler) {
        List<ClickHandler> live = handlers.get();
        if (live == null) {
            throw new IllegalStateException("this dialog has already been clicked");
        }
        int index = live.size();
        live.add(handler);
        return (response, audience) -> {
            if (audience instanceof Player player) {
                click(index, player, response);
            }
        };
    }

    /** Runs the handler at {@code index}, if nothing in this dialog has been clicked yet. */
    void click(int index, @NotNull Player player, @NotNull DialogResponseView response) {
        List<ClickHandler> live = handlers.getAndSet(null);
        if (live == null) {
            return;
        }
        try {
            live.get(index).click(player, response);
        } catch (RuntimeException e) {
            StyledLog.error(logger, "Dialogs", "A menu button's click handler failed", e);
        }
    }

    /** Whether a click has already let go of the handlers. */
    boolean released() {
        return handlers.get() == null;
    }
}
