package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav;

import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * A screen still to be opened: the data it needs, and how to build it once that data is in.
 * <p>
 * {@link MenuNavigator#show} runs {@code build} on the main thread, so a screen may read Bukkit
 * state while it is built. {@code data} may complete on any thread.
 *
 * @param data  the load the screen waits for
 * @param build the screen, or a refusal, from what loaded; main thread
 * @param <T>   what loads
 */
public record Pending<T>(@NotNull CompletableFuture<T> data, @NotNull Function<? super T, Opening> build) {

    /** A screen already built, such as a stand-in parent that needs nothing loaded. */
    public static @NotNull Pending<NavigableMenu> now(@NotNull NavigableMenu menu) {
        return new Pending<>(CompletableFuture.completedFuture(menu), Opening::screen);
    }
}
