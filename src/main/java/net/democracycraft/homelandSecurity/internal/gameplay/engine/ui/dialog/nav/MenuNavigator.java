package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The trail of screens a player walked to get where they are, so that back is a memory rather than
 * a guess.
 * <p>
 * Screens push themselves on as they open and ask to go {@link #back(Player)}; none of them needs
 * to know what opened it. That is what lets the same screen be reached from two places, and what
 * removes the parent's page number from every child's constructor.
 * <p>
 * Trails are keyed by player and are per-session state, not game state: nothing here is persisted,
 * and a player who logs out is {@link #forget(Player) forgotten}.
 */
public final class MenuNavigator {

    private static final Map<UUID, Deque<NavigableMenu>> TRAILS = new ConcurrentHashMap<>();

    private MenuNavigator() {
    }

    /**
     * Opens a screen as the start of a fresh trail, discarding any earlier one. Back from here
     * closes the dialog, because there is nothing underneath it. This is what a command should use.
     */
    public static void openRoot(@NotNull Player player, @NotNull NavigableMenu menu) {
        Deque<NavigableMenu> trail = new ArrayDeque<>();
        trail.push(menu);
        TRAILS.put(player.getUniqueId(), trail);
        show(player, menu);
    }

    /**
     * Opens a screen on top of the current one. Back from it returns to whatever the player was
     * actually looking at, rather than to whatever this screen assumes that was.
     */
    public static void open(@NotNull Player player, @NotNull NavigableMenu menu) {
        Deque<NavigableMenu> trail = TRAILS.computeIfAbsent(player.getUniqueId(), ignored -> new ArrayDeque<>());
        synchronized (trail) {
            trail.push(menu);
        }
        show(player, menu);
    }

    /**
     * Swaps the screen the player is on for another view of the same screen - the next page of the
     * same list, the same list under a new search - without deepening the trail. Back from the new
     * view still returns wherever the old one would have.
     */
    public static void replace(@NotNull Player player, @NotNull NavigableMenu menu) {
        Deque<NavigableMenu> trail = TRAILS.computeIfAbsent(player.getUniqueId(), ignored -> new ArrayDeque<>());
        synchronized (trail) {
            trail.poll();
            trail.push(menu);
        }
        show(player, menu);
    }

    /**
     * Returns to the screen this one was opened from, rebuilt against current state so the player
     * does not walk back onto a stale list. Closes the dialog when there is nothing underneath.
     */
    public static void back(@NotNull Player player) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        if (trail == null) {
            player.closeDialog();
            return;
        }

        NavigableMenu previous;
        synchronized (trail) {
            if (trail.size() < 2) {
                TRAILS.remove(player.getUniqueId());
                player.closeDialog();
                return;
            }
            trail.pop();
            previous = trail.pop().reopen();
            trail.push(previous);
        }
        show(player, previous);
    }

    /**
     * Whether back from the current screen has somewhere to land, rather than closing the dialog.
     * For actions that want to fall back to opening a known screen when the trail is a lone root -
     * a case opened straight from a command has no board underneath it.
     */
    public static boolean hasPrevious(@NotNull Player player) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        if (trail == null) {
            return false;
        }
        synchronized (trail) {
            return trail.size() >= 2;
        }
    }

    /**
     * Re-renders the screen the player is on against current state without moving in the trail.
     * For use after an action that changes what that screen shows.
     */
    public static void refresh(@NotNull Player player) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        if (trail == null) {
            return;
        }

        NavigableMenu current;
        synchronized (trail) {
            NavigableMenu top = trail.poll();
            if (top == null) {
                return;
            }
            current = top.reopen();
            trail.push(current);
        }
        show(player, current);
    }

    /**
     * Drops a player's trail. Menus hold their case and its contents, so without this a logout
     * would leave that reachable for as long as the server runs.
     */
    public static void forget(@NotNull Player player) {
        TRAILS.remove(player.getUniqueId());
    }

    private static void show(@NotNull Player player, @NotNull NavigableMenu menu) {
        menu.showTo(player);
    }
}
