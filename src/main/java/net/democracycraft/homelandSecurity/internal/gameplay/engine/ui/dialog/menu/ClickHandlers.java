package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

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

    private static final Logger LOGGER = LoggerFactory.getLogger(ClickHandlers.class);

    private final AtomicReference<List<ClickHandler>> handlers = new AtomicReference<>(new ArrayList<>());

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
            LOGGER.error("A menu button's click handler failed", e);
        }
    }

    /** Whether a click has already let go of the handlers. */
    boolean released() {
        return handlers.get() == null;
    }
}
