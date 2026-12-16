package com.minecraftcitiesnetwork.homelandsecurity.dialog.nav;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * What a screen's loaded data opens: the screen, a refusal saying why there is none, no screen for a
 * player who may not see it, or another load the screen still waits for.
 * <p>
 * A refusal lands where a failed load lands: on the screen the player asked from, or on the loading
 * screen when there is nothing under it. So "not ready" or "you owe nothing" never goes to chat
 * behind an open dialog.
 */
public sealed interface Opening {

    /** The screen to show, with {@code status} at the top; {@link StatusLine#none()} for none of its own. */
    record Screen(@NotNull NavigableMenu menu, @NotNull StatusLine status) implements Opening {
        public Screen {
            Objects.requireNonNull(menu, "menu");
            Objects.requireNonNull(status, "status");
        }
    }

    /** No screen, and the red line that says why. */
    record Refused(@NotNull StatusLine status) implements Opening {
        public Refused {
            Objects.requireNonNull(status, "status");
        }
    }

    /**
     * No screen, because the player may not see the one asked for, so nothing was loaded for it: the
     * navigator answers as it does to a screen it does not permit. For a load that would change
     * something for the player it shows, such as creating the record a file reads.
     */
    record NotPermitted() implements Opening {
    }

    /**
     * No screen yet: what loaded leads to another load, such as a typed name found, whose file is
     * still to be read. The player stays on the same loading screen until {@code next} is in.
     */
    record Then(@NotNull Pending<?> next) implements Opening {
        public Then {
            Objects.requireNonNull(next, "next");
        }
    }

    /** Shows {@code menu}. */
    static @NotNull Opening screen(@NotNull NavigableMenu menu) {
        return new Screen(menu, StatusLine.none());
    }

    /** Shows {@code menu} with {@code status} at the top. */
    static @NotNull Opening screen(@NotNull NavigableMenu menu, @NotNull StatusLine status) {
        return new Screen(menu, status);
    }

    /** Goes on to load {@code next}, and opens what it opens, where the first load was to open. */
    static @NotNull Opening then(@NotNull Pending<?> next) {
        return new Then(next);
    }

    /** Shows no screen, as for a screen the player may not see: the dialog closes, or a landing goes on down the trail. */
    static @NotNull Opening notPermitted() {
        return new NotPermitted();
    }

    /** Shows no screen, and {@code status} where the screen was asked from. */
    static @NotNull Opening refused(@NotNull StatusLine status) {
        return new Refused(status);
    }
}
