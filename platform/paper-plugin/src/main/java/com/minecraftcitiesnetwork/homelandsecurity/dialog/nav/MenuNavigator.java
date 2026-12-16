package com.minecraftcitiesnetwork.homelandsecurity.dialog.nav;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.CompletionException;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The trail of screens a player walked to get where they are, so that back is a memory rather than
 * a guess.
 * <p>
 * Screens push themselves on as they open and ask to go {@link #back(Player)}; none of them needs
 * to know what opened it. That is what lets the same screen be reached from two places, and what
 * removes the parent's page number from every child's constructor.
 * <p>
 * A screen is placed only for a player it {@link NavigableMenu#permitted permits}. For anyone else the
 * dialog closes, the answer the button gate gives, so a button that opens a screen asks nothing itself.
 * The end of an action is the exception: its landing passes over every screen the player may not see,
 * so the result line always reaches a screen they may. An action with nothing left to land on, such
 * as one confirmed on a confirmation opened as a root, shows the screen it came from again under the
 * line, never a closed dialog. Nothing lands for a player who has left the screen it was asked from:
 * a load, a reload or an action that finishes after they moved on shows nothing. An action's loading
 * screen cannot be left, so only another screen opened meanwhile, such as by a command, moves them on.
 * <p>
 * The status line - the result of the last action - belongs to the navigator, not to the screen.
 * Each way of showing a screen takes an optional {@link StatusLine} and hands it to
 * {@link NavigableMenu#showTo(Player, StatusLine)}; the screen draws it and keeps nothing.
 * <p>
 * A screen put back on top - by Back, a refresh or the end of an action - is rebuilt with
 * {@link NavigableMenu#reopen()}, and read again first when it has a {@link NavigableMenu#reload}.
 * <p>
 * Trails are keyed by player and are per-session state, not game state: nothing here is persisted,
 * and a player who logs out is {@link #forget(Player) forgotten}.
 */
public final class MenuNavigator {

    /** Where {@link #show} puts a screen on the trail. */
    public enum Placement {
        /** The start of a fresh trail. What a command uses. */
        ROOT,
        /** On top of the screen the player is on, so Back returns to it. */
        ON_TOP,
        /** In place of the screen the player is on, without deepening the trail. */
        REPLACE
    }

    private static final @NotNull String LOG_PREFIX = "Dialogs";

    // Read and changed on the main thread only: every load and action hops back before it lands.
    private static final @NotNull Map<UUID, Deque<NavigableMenu>> TRAILS = new HashMap<>();

    private MenuNavigator() {
    }

    /**
     * Opens a screen as the start of a fresh trail, discarding any earlier one. Back from here
     * closes the dialog, because there is nothing underneath it. This is what a command should use.
     */
    public static void openRoot(@NotNull Player player, @NotNull NavigableMenu menu) {
        openRoot(player, menu, StatusLine.none());
    }

    /** {@link #openRoot(Player, NavigableMenu)}, with {@code status} at the top. */
    public static void openRoot(@NotNull Player player, @NotNull NavigableMenu menu, @NotNull StatusLine status) {
        if (refused(player, menu)) {
            return;
        }
        startTrail(player, menu);
        menu.showTo(player, status);
    }

    /**
     * Opens a screen on top of the current one. Back from it returns to whatever the player was
     * actually looking at, rather than to whatever this screen assumes that was.
     */
    public static void open(@NotNull Player player, @NotNull NavigableMenu menu) {
        open(player, menu, StatusLine.none());
    }

    /** {@link #open(Player, NavigableMenu)}, with {@code status} at the top. */
    public static void open(@NotNull Player player, @NotNull NavigableMenu menu, @NotNull StatusLine status) {
        if (refused(player, menu)) {
            return;
        }
        Deque<NavigableMenu> trail = trail(player);
        trail.push(menu);
        menu.showTo(player, status);
    }

    /**
     * Swaps the screen the player is on for another view of the same screen - the next page of the
     * same list, the same list under a new search, a form shown again with what was typed - without
     * deepening the trail. Back from the new view still returns wherever the old one would have.
     */
    public static void replace(@NotNull Player player, @NotNull NavigableMenu menu) {
        replace(player, menu, StatusLine.none());
    }

    /**
     * {@link #replace(Player, NavigableMenu)}, with {@code status} at the top. A form refuses what
     * was typed this way: itself again, holding what was typed, under a red line naming the fix.
     */
    public static void replace(@NotNull Player player, @NotNull NavigableMenu menu, @NotNull StatusLine status) {
        if (refused(player, menu)) {
            return;
        }
        setTop(player, menu);
        menu.showTo(player, status);
    }

    /**
     * Opens the screen built from {@code data}, where {@code placement} says. {@code build} runs on
     * the main thread once {@code data} is in, and gives the screen or a refusal.
     * <p>
     * While {@code data} loads, the player sees a loading screen on top of the one they asked from
     * (or as a new root for {@link Placement#ROOT}), which their Back or Close leaves as usual. A
     * screen that arrives after they have left it is dropped. When {@code data} is already in, the
     * screen opens at once with no loading screen. An {@link Opening#then} keeps the same loading
     * screen up for the load it names.
     * <p>
     * A refusal, a failed load, a {@code build} that throws and a {@code build} that gives no opening
     * all land in the same place: as a red line on the screen the player asked from, or on the loading screen
     * when nothing is under it. A failure is logged and shown as the style's load-failed line.
     * Nothing goes to chat.
     * <p>
     * Call it on the main thread. The screen is shown only while the player is online.
     */
    public static <T> void show(@NotNull DialogHost plugin,
                                @NotNull Player player,
                                @NotNull Placement placement,
                                @NotNull CompletableFuture<T> data,
                                @NotNull Function<? super T, Opening> build) {
        show(plugin, player, placement, new Pending<>(data, build));
    }

    /**
     * {@link #show(DialogHost, Player, Placement, CompletableFuture, Function)}, for a screen
     * that hands out its load as a {@link Pending}, so the same load can also be a fallback to
     * {@link #completeOnto(DialogHost, Player, StatusLine, Predicate, Placement, Supplier)}.
     */
    public static void show(@NotNull DialogHost plugin,
                            @NotNull Player player,
                            @NotNull Placement placement,
                            @NotNull Pending<?> pending) {
        show(plugin.plugin(), loadingScreen(plugin, player), failedLoad(plugin), player, placement, pending, StatusLine.none());
    }

    /**
     * The one path under every {@code show}, given the loading screen and the failure line.
     *
     * @param status shown on the screen when its opening carries no status of its own; may be none
     */
    static <T> void show(@NotNull Plugin plugin,
                         @NotNull NavigableMenu loading,
                         @NotNull Supplier<StatusLine> failed,
                         @NotNull Player player,
                         @NotNull Placement placement,
                         @NotNull Pending<T> pending,
                         @NotNull StatusLine status) {
        show(plugin, loading, failed, player, placement, false, pending, status);
    }

    /**
     * {@link #show(Plugin, NavigableMenu, Supplier, Player, Placement, Pending, StatusLine)}, as the
     * fallback of a landing when {@code landing} is true. Then the trail stays under the loading screen
     * even for {@link Placement#ROOT}, until the screen is placed. A refusal, a failure, or a screen
     * the player may not see lands on the trail, as {@link #landOnTrail} does, never on a closed dialog.
     */
    static <T> void show(@NotNull Plugin plugin,
                         @NotNull NavigableMenu loading,
                         @NotNull Supplier<StatusLine> failed,
                         @NotNull Player player,
                         @NotNull Placement placement,
                         boolean landing,
                         @NotNull Pending<T> pending,
                         @NotNull StatusLine status) {
        if (pending.data().isDone()) {
            settle(plugin, loading, false, failed, player, placement, landing, pending, status);
            return;
        }
        if (placement == Placement.ROOT && !landing) {
            openRoot(player, loading);
        } else {
            open(player, loading);
        }
        await(plugin, loading, failed, player, placement, landing, pending, status);
    }

    /** Settles {@code pending} once it is in, while the player is still on {@code loading}. */
    private static <T> void await(@NotNull Plugin plugin,
                                  @NotNull NavigableMenu loading,
                                  @NotNull Supplier<StatusLine> failed,
                                  @NotNull Player player,
                                  @NotNull Placement placement,
                                  boolean landing,
                                  @NotNull Pending<T> pending,
                                  @NotNull StatusLine status) {
        pending.data().whenComplete((_, _) -> onMain(plugin, player, () -> {
            if (isShowing(player, loading)) {
                settle(plugin, loading, true, failed, player, placement, landing, pending, status);
            }
        }));
    }

    /** Shows what a finished load opens. Main thread. */
    private static <T> void settle(@NotNull Plugin plugin,
                                   @NotNull NavigableMenu loading,
                                   boolean loadingShown,
                                   @NotNull Supplier<StatusLine> failed,
                                   @NotNull Player player,
                                   @NotNull Placement placement,
                                   boolean landing,
                                   @NotNull Pending<T> pending,
                                   @NotNull StatusLine status) {
        switch (opening(plugin, player, pending, failed)) {
            case Opening.Screen(NavigableMenu menu, StatusLine own) -> {
                if (loadingShown && (placement != Placement.ROOT || landing)) {
                    dropTop(player);
                }
                if (landing && !menu.permitted(player)) {
                    landOnTrail(player, own.isNone() ? status : own);
                } else {
                    place(player, placement, menu, own.isNone() ? status : own);
                }
            }
            case Opening.Refused(StatusLine refusal) ->
                    showRefusal(player, loading, loadingShown, placement, landing, refusal);
            case Opening.NotPermitted() -> {
                // What a screen the player may not see gets: a landing goes on down the trail, anything
                // else closes the dialog and forgets the trail.
                if (landing) {
                    if (loadingShown) {
                        dropTop(player);
                    }
                    landOnTrail(player, status);
                } else {
                    forget(player);
                    player.closeDialog();
                }
            }
            case Opening.Then(Pending<?> next) -> {
                if (loadingShown) {
                    await(plugin, loading, failed, player, placement, landing, next, status);
                } else {
                    show(plugin, loading, failed, player, placement, landing, next, status);
                }
            }
        }
    }

    /**
     * What {@code pending} opens. When it failed or opened nothing, that is logged and it is a refusal
     * under {@code failed}'s line.
     */
    private static <T> @NotNull Opening opening(@NotNull Plugin plugin,
                                                @NotNull Player player,
                                                @NotNull Pending<T> pending,
                                                @NotNull Supplier<StatusLine> failed) {
        Throwable failure;
        try {
            Opening opening = pending.build().apply(pending.data().join());
            if (opening != null) {
                return opening;
            }
            failure = null;
        } catch (CompletionException | CancellationException loadFailed) {
            failure = Failures.unwrap(loadFailed);
        } catch (RuntimeException buildFailed) {
            failure = buildFailed;
        }
        StyledLog.Entry entry = StyledLog.entry(LOG_PREFIX, "A screen could not be loaded.")
                .field("player", player.getName());
        if (failure == null) {
            entry.field("cause", "the load opened no screen").error(plugin.getLogger());
        } else {
            entry.error(plugin.getLogger(), failure);
        }
        return Opening.refused(failed.get());
    }

    /**
     * Turns down a screen that has nothing to load, such as one whose manager has not loaded yet:
     * {@code status} lands where {@link #show} would put a refusal. That is the screen the player
     * asked from, or, with nothing under it or for {@link Placement#ROOT}, a screen showing the line
     * alone with Close. Call it on the main thread.
     */
    public static void refuse(@NotNull DialogHost plugin,
                              @NotNull Player player,
                              @NotNull Placement placement,
                              @NotNull StatusLine status) {
        showRefusal(player, loadingScreen(plugin, player), false, placement, false, status);
    }

    /** {@link #refuse} with the style's not-ready line, for a screen whose manager has not loaded yet. */
    public static void notReady(@NotNull DialogHost plugin,
                                @NotNull Player player,
                                @NotNull Placement placement) {
        refuse(plugin, player, placement, StatusLine.error(plugin.dialogStyle().notReadyStatus()));
    }

    /**
     * Shows {@code status} where the screen was asked from: the screen under the loading screen, or
     * the top of the trail when no loading screen went up. With nothing to show it on, or for a new
     * root, the loading screen shows it alone. For a landing's fallback ({@code landing}) it lands as
     * {@link #landOnTrail} does, passing over the screens the player may not see.
     */
    private static void showRefusal(@NotNull Player player,
                               @NotNull NavigableMenu loading,
                               boolean loadingShown,
                               @NotNull Placement placement,
                               boolean landing,
                               @NotNull StatusLine status) {
        if (landing) {
            if (loadingShown) {
                dropTop(player);
            }
            if (!landOnPermitted(player, status)) {
                openRoot(player, loading, status);
            }
            return;
        }
        if (loadingShown) {
            if (hasPrevious(player)) {
                dropTop(player);
                showTop(player, status);
            } else {
                loading.showTo(player, status);
            }
            return;
        }
        if (placement != Placement.ROOT && showTop(player, status)) {
            return;
        }
        openRoot(player, loading, status);
    }

    /**
     * Runs a button's action and lands where its {@link Outcome} says, the way a confirmation does.
     * For any button whose action waits on something or can fail: a payment, a save, a reload.
     * <p>
     * {@code action} runs at once, on the main thread. Its future may complete on any thread, so build
     * only text in it. While it runs, a loading screen stands in place of {@code screen}. It has no
     * exit and Escape does nothing, so the player cannot leave it: an action, once confirmed, is
     * carried out, and its outcome lands on them. Its one button only hides the window, and the
     * outcome still lands. An action decided at once puts up no loading screen.
     * <p>
     * Nobody is stuck on it. Every slow action ends on work that finishes or fails: a query or save on
     * the database's executor, a Treasury call on the plugin's Treasury worker, a Vault charge on the
     * main thread, a config reload, and a lookup by name, bounded by {@code Delays.within}. Were one to
     * hang, the button that hides the window still lets the player go.
     * <p>
     * The outcome lands on the main thread, and only while the player is online and still on
     * {@code screen} or on that loading screen. It is dropped only
     * for a player who went offline or opened another screen meanwhile, such as by a command: the
     * action has still been carried out, a failure is still logged, and an outcome with a line is
     * logged as not shown, since chat would be hidden behind the screen they opened.
     * <p>
     * {@link Outcome#refused} shows {@code screen} again with its line. {@link Outcome#inWorld()} means the
     * action put the player in the world, and nothing is shown; a loading screen still up is closed. A
     * failure, thrown or completed with, is logged once and lands on the screen with the style's
     * action-failed line. A refusal the action expects, such as one the voider reports, is an
     * {@code Outcome} made inside the future, not a failure. An outcome or a failure that finds nothing
     * on the trail to land on, as for a confirmation opened as a root, shows {@code screen} again as the
     * root, rebuilt, under its line: its own build leaves out a button that can no longer act.
     * <p>
     * The permission gate has already run: the button was gated by {@code screen}'s
     * {@link NavigableMenu#permitted}, and any screen the outcome lands on is gated as it is placed.
     *
     * @param screen the screen the button is on
     */
    public static void act(@NotNull DialogHost plugin,
                           @NotNull Player player,
                           @NotNull NavigableMenu screen,
                           @NotNull Supplier<CompletableFuture<Outcome>> action) {
        act(plugin, waitingScreen(plugin, player), player, screen, action);
    }

    /** {@link #act(DialogHost, Player, NavigableMenu, Supplier)}, given the loading screen. */
    static void act(@NotNull DialogHost plugin,
                    @NotNull NavigableMenu loading,
                    @NotNull Player player,
                    @NotNull NavigableMenu screen,
                    @NotNull Supplier<CompletableFuture<Outcome>> action) {
        CompletableFuture<Outcome> acting;
        try {
            acting = action.get();
        } catch (RuntimeException failure) {
            acting = CompletableFuture.failedFuture(failure);
        }
        NavigableMenu waitingOn = screen;
        if (!acting.isDone() && isShowing(player, screen)) {
            replace(player, loading);
            waitingOn = loading;
        }
        NavigableMenu standIn = waitingOn;
        acting.whenComplete((completed, failure) -> onMain(plugin.plugin(), player, () -> {
            if (failure != null) {
                logFailedAction(plugin, player, screen, failure);
            }
            boolean inWorld = failure == null && completed.landing() == Outcome.Landing.IN_WORLD;
            if (!isShowing(player, standIn)) {
                if (failure == null && !inWorld) {
                    logUnshownOutcome(plugin, player, screen);
                }
                return;
            }
            if (standIn != screen) {
                setTop(player, screen);
                if (inWorld) {
                    player.closeDialog();
                    return;
                }
            }
            if (failure != null) {
                landFailure(plugin, player, screen);
            } else {
                land(plugin, player, screen, completed);
            }
        }));
    }

    private static void logFailedAction(@NotNull DialogHost plugin, @NotNull Player player,
                                        @NotNull NavigableMenu screen, @NotNull Throwable failure) {
        StyledLog.entry(LOG_PREFIX, "A screen's action failed.")
                .field("screen", screen.getClass().getSimpleName())
                .field("player", player.getName())
                .error(plugin.plugin().getLogger(), Failures.unwrap(failure));
    }

    /** An outcome that found the player on another screen, so its line was never shown. */
    private static void logUnshownOutcome(@NotNull DialogHost plugin, @NotNull Player player,
                                          @NotNull NavigableMenu screen) {
        StyledLog.entry(LOG_PREFIX, "A screen's action finished after the player had moved on; its result was not shown.")
                .field("screen", screen.getClass().getSimpleName())
                .field("player", player.getName())
                .info(plugin.plugin().getLogger());
    }

    /** Shows the style's action-failed line where a failed action lands, {@code screen} being on top. Main thread. */
    private static void landFailure(@NotNull DialogHost plugin, @NotNull Player player,
                                    @NotNull NavigableMenu screen) {
        cutTo(player, _ -> true);
        landOnTrail(player, StatusLine.error(plugin.dialogStyle().actionFailedStatus()), screen);
    }

    /** Shows where an action's outcome says, {@code screen} being on top of the trail. Main thread. */
    private static void land(@NotNull DialogHost plugin,
                             @NotNull Player player,
                             @NotNull NavigableMenu screen,
                             @NotNull Outcome outcome) {
        switch (outcome.landing()) {
            case IN_WORLD -> {
            }
            case STAY -> replace(player, screen.reopen(), outcome.status());
            case TRAIL -> {
                Optional<Supplier<? extends Pending<?>>> fallback =
                        cutTo(player, outcome.match()) ? Optional.empty() : outcome.ifAbsent();
                fallback.ifPresentOrElse(
                        ifAbsent -> showFallback(plugin, player, outcome.status(), outcome.fallbackAt(), ifAbsent),
                        () -> landOnTrail(player, outcome.status(), screen));
            }
        }
    }

    /**
     * {@link #onMain} as an executor, for an action that goes on from a result off the main thread:
     * {@code lookup.thenApplyAsync(found -> ..., MenuNavigator.mainThread(plugin, player))}. A task for
     * a player who has gone offline is dropped, so nothing lands.
     */
    public static @NotNull Executor mainThread(@NotNull Plugin plugin, @NotNull Player player) {
        return task -> onMain(plugin, player, task);
    }

    /**
     * Runs {@code task} on the main thread, and only if {@code player} is still online by then. On
     * the main thread it runs at once; from any other thread it waits for the next tick. For the end
     * of any work off the main thread that goes on to show a screen.
     */
    public static void onMain(@NotNull Plugin plugin, @NotNull Player player, @NotNull Runnable task) {
        Runnable whileOnline = () -> {
            if (player.isOnline()) {
                task.run();
            }
        };
        if (plugin.getServer().isPrimaryThread()) {
            whileOnline.run();
        } else if (plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTask(plugin, whileOnline);
        }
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
        if (trail.size() < 2) {
            TRAILS.remove(player.getUniqueId());
            player.closeDialog();
            return;
        }
        trail.pop();
        previous = trail.pop().reopen();
        trail.push(previous);
        showAgain(player, previous, StatusLine.none());
    }

    /**
     * {@link #back(Player)}, except that with nothing underneath it opens {@code parent} as the start
     * of a new trail rather than closing. For a screen that can be opened on its own, by a command,
     * and still belongs under another.
     */
    public static void back(@NotNull Player player, @NotNull Supplier<? extends NavigableMenu> parent) {
        if (hasPrevious(player)) {
            back(player);
        } else {
            openRoot(player, parent.get());
        }
    }

    /**
     * Whether back from the current screen has somewhere to land, rather than closing the dialog.
     */
    public static boolean hasPrevious(@NotNull Player player) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        if (trail == null) {
            return false;
        }
        return trail.size() >= 2;
    }

    /**
     * The label for the current screen's exit button. On a root it is {@code closeLabel}. Otherwise it
     * is {@code backPrefix} followed by the previous screen's {@link NavigableMenu#subject() subject}.
     */
    public static @NotNull Component backLabel(@NotNull Player player,
                                               @NotNull Component closeLabel,
                                               @NotNull Component backPrefix) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        if (trail == null) {
            return closeLabel;
        }
        Iterator<NavigableMenu> fromTop = trail.iterator();
        if (!fromTop.hasNext()) {
            return closeLabel;
        }
        fromTop.next();
        return fromTop.hasNext() ? backPrefix.append(fromTop.next().subject()) : closeLabel;
    }

    /**
     * Ends an action. Drops every confirmation on top of the trail, then shows the screen left on top
     * with {@code status} at the top. Closes the dialog when nothing is left.
     * <p>
     * Every landing - this one and each {@code completeOnto} - passes over the screens the player may
     * not see, such as a screen whose node went while they were on it, or a case board for an admin
     * who reached a case from Admin Search. It lands on the nearest screen under them that the player
     * may see, with {@code status}, and closes the dialog only when there is none. The end of
     * {@link #act} shows the screen it was run from instead of closing.
     */
    public static void complete(@NotNull Player player, @NotNull StatusLine status) {
        cutTo(player, _ -> true);
        landOnTrail(player, status);
    }

    /**
     * Ends an action on the nearest screen that {@code match} accepts and the player may see. Drops
     * every confirmation on top of the trail, then cuts the trail down to that screen and shows it,
     * rebuilt, with {@code status} at the top. When none matches, it shows the nearest screen left
     * that the player may see instead, and closes the dialog when nothing is left.
     *
     * @param status the line at the top, or {@link StatusLine#none()} to go back to the screen with none
     * @param match  the screen to land on, such as {@code CaseAdminMenu.class::isInstance}
     */
    public static void completeOnto(@NotNull Player player,
                                    @NotNull StatusLine status,
                                    @NotNull Predicate<? super NavigableMenu> match) {
        cutTo(player, match);
        landOnTrail(player, status);
    }

    /**
     * {@link #completeOnto(Player, StatusLine, Predicate)}, except that when no screen on the trail
     * matches, {@code ifAbsent} opens through {@link #show} where {@code fallbackAt} says, with
     * {@code status} at the top. {@link Placement#ROOT} names a stand-in parent for a screen that can
     * be opened by a command with nothing under it, such as the case board after a case opened by
     * command is solved. {@link Placement#ON_TOP} opens it over the screen left on top, such as a
     * debtor's file from a debt not reached through that file. The trail stays under the fallback's
     * loading screen. A fallback the player may not see, such as the case board for somebody without
     * its permission, is not opened: the player lands on the nearest screen on the trail they may see,
     * with {@code status}. A caller that already knows the player may not see it calls
     * {@link #completeOnto(Player, StatusLine, Predicate)} instead, so nothing is loaded only to be
     * thrown away.
     */
    public static void completeOnto(@NotNull DialogHost plugin,
                                    @NotNull Player player,
                                    @NotNull StatusLine status,
                                    @NotNull Predicate<? super NavigableMenu> match,
                                    @NotNull Placement fallbackAt,
                                    @NotNull Supplier<? extends Pending<?>> ifAbsent) {
        if (cutTo(player, match)) {
            landOnTrail(player, status);
        } else {
            showFallback(plugin, player, status, fallbackAt, ifAbsent);
        }
    }

    /**
     * The one trail cut under {@link #complete}, {@link #completeOnto} and the end of {@link #act}:
     * drops every confirmation on top of the trail, then, when a screen {@code match} accepts and the
     * player may see is on it, drops every screen above that one.
     *
     * @return whether such a screen is on the trail
     */
    private static boolean cutTo(@NotNull Player player, @NotNull Predicate<? super NavigableMenu> match) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        Predicate<NavigableMenu> target = menu -> match.test(menu) && menu.permitted(player);
        boolean found = false;
        if (trail != null) {
            while (!trail.isEmpty() && trail.peek().isConfirmation()) {
                trail.pop();
            }
            found = trail.stream().anyMatch(target);
            if (found) {
                while (!target.test(trail.peek())) {
                    trail.pop();
                }
            }
        }
        return found;
    }

    /** Opens a landing's fallback where {@code fallbackAt} says, the trail staying under its loading screen. */
    private static void showFallback(@NotNull DialogHost plugin, @NotNull Player player,
                                     @NotNull StatusLine status, @NotNull Placement fallbackAt,
                                     @NotNull Supplier<? extends Pending<?>> ifAbsent) {
        show(plugin.plugin(), loadingScreen(plugin, player), failedLoad(plugin), player, fallbackAt, true, ifAbsent.get(),
                status);
    }

    /**
     * Ends a landing on the nearest screen on the trail the player may see: drops every screen above
     * it, and shows it rebuilt with {@code status}. When the trail holds none, closes the dialog.
     */
    private static void landOnTrail(@NotNull Player player, @NotNull StatusLine status) {
        if (!landOnPermitted(player, status)) {
            player.closeDialog();
        }
    }

    /**
     * {@link #landOnTrail(Player, StatusLine)}, except that when the trail holds no screen the player
     * may see, it shows {@code actedFrom} again as the root, rebuilt, with {@code status}, if the
     * player may still see it, and otherwise closes the dialog.
     */
    private static void landOnTrail(@NotNull Player player, @NotNull StatusLine status,
                                    @NotNull NavigableMenu actedFrom) {
        if (landOnPermitted(player, status)) {
            return;
        }
        if (!actedFrom.permitted(player)) {
            player.closeDialog();
            return;
        }
        NavigableMenu again = actedFrom.reopen();
        startTrail(player, again);
        showAgain(player, again, status);
    }

    /**
     * {@link #landOnTrail}, except that a trail holding no screen the player may see is forgotten and
     * nothing is shown or closed.
     *
     * @return whether a screen was shown
     */
    private static boolean landOnPermitted(@NotNull Player player, @NotNull StatusLine status) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        NavigableMenu landing = null;
        if (trail != null) {
            while (landing == null && !trail.isEmpty()) {
                // Asked before the rebuild, so a screen passed over is not rebuilt for nothing.
                NavigableMenu top = trail.pop();
                if (top.permitted(player)) {
                    landing = top.reopen();
                    trail.push(landing);
                }
            }
        }
        if (landing == null) {
            TRAILS.remove(player.getUniqueId());
            return false;
        }
        showAgain(player, landing, status);
        return true;
    }

    /**
     * Whether a landing would find a screen {@code match} accepts: one on the trail, other than a
     * confirmation or the loading screen standing in for one, that the player may see. For an action
     * that chooses where to land by what the trail holds, which may ask while its loading screen is up:
     * the screen it stands in for is put back before the outcome lands.
     */
    public static boolean onTrail(@NotNull Player player, @NotNull Predicate<? super NavigableMenu> match) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        if (trail == null) {
            return false;
        }
        return trail.stream().anyMatch(menu -> !menu.isConfirmation() && !menu.isStandIn()
                && match.test(menu) && menu.permitted(player));
    }

    /**
     * Re-renders the screen the player is on against current state without moving in the trail.
     * For use after an action that changes what that screen shows.
     */
    public static void refresh(@NotNull Player player) {
        showTop(player, StatusLine.none());
    }

    /**
     * {@link #refresh(Player)}, with {@code status} at the top: a row that found what it opens gone
     * shows its list again, under a red line saying so.
     */
    public static void refresh(@NotNull Player player, @NotNull StatusLine status) {
        showTop(player, status);
    }

    /**
     * Drops a player's trail. Menus hold their case and its contents, so without this a logout
     * would leave that reachable for as long as the server runs.
     */
    public static void forget(@NotNull Player player) {
        TRAILS.remove(player.getUniqueId());
    }

    /**
     * Whether {@code menu} is turned down because {@code player} may not see it. Then the dialog closes
     * and the trail goes with it, since nothing is left on screen.
     */
    private static boolean refused(@NotNull Player player, @NotNull NavigableMenu menu) {
        if (menu.permitted(player)) {
            return false;
        }
        forget(player);
        player.closeDialog();
        return true;
    }

    private static @NotNull Deque<NavigableMenu> trail(@NotNull Player player) {
        return TRAILS.computeIfAbsent(player.getUniqueId(), _ -> new ArrayDeque<>());
    }

    private static void place(@NotNull Player player, @NotNull Placement placement, @NotNull NavigableMenu menu,
                              @NotNull StatusLine status) {
        switch (placement) {
            case ROOT -> openRoot(player, menu, status);
            case ON_TOP -> open(player, menu, status);
            case REPLACE -> replace(player, menu, status);
        }
    }

    /**
     * Shows the screen on top of the trail, rebuilt, with {@code status} at the top.
     *
     * @return false when the trail is empty and nothing was shown
     */
    private static boolean showTop(@NotNull Player player, @NotNull StatusLine status) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        if (trail == null) {
            return false;
        }
        NavigableMenu current;
        NavigableMenu top = trail.poll();
        if (top == null) {
            return false;
        }
        current = top.reopen();
        trail.push(current);
        showAgain(player, current, status);
        return true;
    }

    /**
     * Shows {@code menu}, just put back on top of the trail, through its {@link NavigableMenu#reload}
     * when it has one, and as it is when it has none. A screen that no longer permits the player is
     * refused here, so Back, a refresh and the end of an action ask its gate as placing it does.
     */
    private static void showAgain(@NotNull Player player, @NotNull NavigableMenu menu, @NotNull StatusLine status) {
        if (refused(player, menu)) {
            return;
        }
        menu.reload(player).ifPresentOrElse(
                reload -> reload(reload, player, menu, reload.pending(), status),
                () -> menu.showTo(player, status));
    }

    /**
     * Shows what {@code pending} builds in place of {@code held}, the screen on top of the trail. While
     * it loads, the reload's loading screen stands in its place, so Back from it goes where Back from
     * {@code held} would. A load the player has left by the time it lands is dropped. A refusal shows
     * {@code held} under its line, and a failure shows {@code held} under the load-failed line.
     */
    private static <T> void reload(@NotNull NavigableMenu.Reload reload,
                                   @NotNull Player player,
                                   @NotNull NavigableMenu held,
                                   @NotNull Pending<T> pending,
                                   @NotNull StatusLine status) {
        if (pending.data().isDone()) {
            settleReload(reload, player, held, pending, status);
            return;
        }
        replace(player, reload.loading());
        pending.data().whenComplete((_, _) -> onMain(reload.plugin(), player, () -> {
            if (isShowing(player, reload.loading())) {
                settleReload(reload, player, held, pending, status);
            }
        }));
    }

    /** Shows what a finished reload opens, in place of the screen on top. Main thread. */
    private static <T> void settleReload(@NotNull NavigableMenu.Reload reload,
                                         @NotNull Player player,
                                         @NotNull NavigableMenu held,
                                         @NotNull Pending<T> pending,
                                         @NotNull StatusLine status) {
        switch (opening(reload.plugin(), player, pending, reload.failed())) {
            case Opening.Screen(NavigableMenu menu, StatusLine own) -> replace(player, menu, own.isNone() ? status : own);
            case Opening.Refused(StatusLine refusal) -> replace(player, held, refusal);
            case Opening.NotPermitted() -> {
                forget(player);
                player.closeDialog();
            }
            case Opening.Then(Pending<?> next) -> reload(reload, player, held, next, status);
        }
    }

    /** Starts a fresh trail holding only {@code menu}, discarding any earlier one, without showing it. */
    private static void startTrail(@NotNull Player player, @NotNull NavigableMenu menu) {
        Deque<NavigableMenu> trail = new ArrayDeque<>();
        trail.push(menu);
        TRAILS.put(player.getUniqueId(), trail);
    }

    /** Puts {@code menu} on top of the trail in place of the screen there, without showing it. */
    private static void setTop(@NotNull Player player, @NotNull NavigableMenu menu) {
        Deque<NavigableMenu> trail = trail(player);
        trail.poll();
        trail.push(menu);
    }

    /** Takes the screen on top off the trail without showing anything. */
    private static void dropTop(@NotNull Player player) {
        Deque<NavigableMenu> trail = trail(player);
        trail.poll();
    }

    /**
     * Whether {@code menu} itself is the screen on top of the player's trail. A load, a reload and an
     * action ask this when they land, so none covers a screen the player has moved on to or reappears
     * after they left.
     */
    private static boolean isShowing(@NotNull Player player, @NotNull NavigableMenu menu) {
        Deque<NavigableMenu> trail = TRAILS.get(player.getUniqueId());
        if (trail == null) {
            return false;
        }
        return trail.peek() == menu;
    }

    static @NotNull NavigableMenu loadingScreen(@NotNull DialogHost plugin, @NotNull Player player) {
        return new LoadingScreen(plugin::dialogStyle, player, true);
    }

    /** The loading screen {@link #act} waits on, which has no way off it but the action's result. */
    static @NotNull NavigableMenu waitingScreen(@NotNull DialogHost plugin, @NotNull Player player) {
        return new LoadingScreen(plugin::dialogStyle, player, false);
    }

    static @NotNull Supplier<StatusLine> failedLoad(@NotNull DialogHost plugin) {
        return () -> StatusLine.error(plugin.dialogStyle().loadFailedStatus());
    }
}
