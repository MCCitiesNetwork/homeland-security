package com.minecraftcitiesnetwork.homelandsecurity.region;

import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Acts on a crossing into or out of a place, a police region or a crime scene, only once the
 * server's own position of the player agrees with it.
 * <p>
 * A crossing is seen in the client's move packet, on the network thread, and the server applies
 * the same move on the main thread: usually before the crossing's task runs, sometimes a tick after,
 * and not at all when it corrects the move. What acts on a crossing reads the server's position, so
 * an exit acted on a tick early had the fugitive check find the prisoner still inside; it started no
 * countdown and nothing asked again.
 * <p>
 * So each crossing waits, a tick at a time, for the server to agree. A player's crossings are acted
 * on in the order they were last seen, so a crossing waits for the ones before it and then for at
 * most {@link #TICKS_TO_AGREE} ticks of its own. One the server never agrees with is dropped, and the
 * tracker is set back to where the server has the player, so their real crossing fires. Seen again
 * then, it is queued behind any crossing already waiting, so it can be acted on after one that was
 * first seen later.
 * <p>
 * A place's crossings alternate: a crossing in the same direction as the one before it for that
 * place, still queued or already acted on, is the same crossing seen twice and is not queued. Setting
 * the tracker back has the next packet compared with an older position, which sees again a crossing
 * already queued or acted on. A world change forgets which way they last crossed, and a disconnect
 * forgets the player. A crossing whose work throws is logged and dropped, and the player's later
 * crossings go on. It is noted as acted on before its work runs, so work that failed half way is not
 * run twice; the crossing is then lost and not tried again, and what it was to do waits for the
 * player's next crossing of that place, or, for an escape, the plugin's fugitive sweep. Everything
 * here but {@link #seen}, {@link #startedAfresh} and {@link #left} runs
 * on the main thread.
 *
 * @param <P> the kind of place crossed
 */
public final class ServerAgreedTransitions<P> {

    private static final @NotNull String LOG_PREFIX = "Crossings";

    /**
     * How many ticks a crossing waits for the server to agree once the crossings before it are done.
     * The server applies a move on the tick after it arrives, so one is enough; a few more allow for
     * a tick that ran long.
     */
    private static final int TICKS_TO_AGREE = 5;

    /** Sets the tracker for a player back to where the server has them. */
    @FunctionalInterface
    public interface ServerPositionTracker {
        void track(@NotNull UUID playerId, @NotNull UUID worldId, @NotNull Vector serverPosition);
    }

    /** What is done once the server agrees a player crossed into or out of a place. */
    @FunctionalInterface
    public interface Crossed<P> {
        void crossed(@NotNull Player player, @NotNull P place, boolean entered);
    }

    /** A crossing still to act on, and how many ticks it has waited at the head of the queue. */
    private final class Pending {
        private final @NotNull P place;
        private final boolean entered;
        private int ticksWaited;

        private Pending(@NotNull P place, boolean entered) {
            this.place = place;
            this.entered = entered;
        }

        private boolean undoes(@NotNull Pending earlier) {
            return entered != earlier.entered && isOf(earlier.place);
        }

        private boolean isOf(@NotNull P other) {
            return identity.apply(place).equals(identity.apply(other));
        }
    }

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull ServerPositionTracker tracker;
    private final @NotNull Function<P, Object> identity;
    private final @NotNull BiPredicate<Player, P> serverHasInside;
    private final @NotNull Crossed<P> crossed;
    /**
     * Each player's crossings still to act on, oldest first, while one waits for a retry. Main thread
     * only.
     */
    private final @NotNull Map<UUID, Deque<Pending>> pending = new HashMap<>();
    /**
     * Which way each player last crossed each place that was acted on, by the place's identity: true
     * into it. Forgotten on a world change and a disconnect. Main thread only.
     */
    private final @NotNull Map<UUID, Map<Object, Boolean>> lastActedOn = new HashMap<>();

    /**
     * @param plugin          the plugin, for the scheduler
     * @param logger          where a crossing whose work failed is logged
     * @param tracker         sets the movement tracker back to the server's position
     * @param identity        what two crossings share when they are of the same place, so a step
     *                        out and back in is seen as one
     * @param serverHasInside whether the server's own position of the player is inside the place,
     *                        judged as the crossing was
     * @param crossed         what is done once the server agrees
     */
    public ServerAgreedTransitions(
            @NotNull Plugin plugin,
            @NotNull Logger logger,
            @NotNull ServerPositionTracker tracker,
            @NotNull Function<P, Object> identity,
            @NotNull BiPredicate<Player, P> serverHasInside,
            @NotNull Crossed<P> crossed
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.tracker = Objects.requireNonNull(tracker, "tracker");
        this.identity = Objects.requireNonNull(identity, "identity");
        this.serverHasInside = Objects.requireNonNull(serverHasInside, "serverHasInside");
        this.crossed = Objects.requireNonNull(crossed, "crossed");
    }

    /**
     * A crossing seen in a move packet. Safe from any thread: it is queued on the main thread, in the
     * order the packets came.
     *
     * @param playerId the player who crossed
     * @param place    the place crossed
     * @param entered  true into it, false out of it
     */
    public void seen(@NotNull UUID playerId, @NotNull P place, boolean entered) {
        onMainThread(() -> queue(playerId, new Pending(place, entered)));
    }

    /**
     * The player changed worlds: which way they last crossed each place is forgotten, so their first
     * position in the new world enters what it is inside. Safe from any thread, and ordered with
     * {@link #seen}: call it after the exits of the world left.
     *
     * @param playerId the player
     */
    public void startedAfresh(@NotNull UUID playerId) {
        onMainThread(() -> lastActedOn.remove(playerId));
    }

    /**
     * The player disconnected: their crossings still to act on and which way they last crossed each
     * place are dropped, so a join inside a place enters it again. Safe from any thread, and ordered
     * with {@link #seen}.
     *
     * @param playerId the player
     */
    public void left(@NotNull UUID playerId) {
        onMainThread(() -> {
            pending.remove(playerId);
            lastActedOn.remove(playerId);
        });
    }

    /** Runs {@code task} on the main thread, in order; nothing once the plugin is disabled. */
    private void onMainThread(@NotNull Runnable task) {
        if (plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTask(plugin, task);
        }
    }

    private void queue(@NotNull UUID playerId, @NotNull Pending crossing) {
        if (repeatsTheOneBefore(playerId, crossing)) {
            return;
        }
        Deque<Pending> waiting = pending.get(playerId);
        if (waiting != null) {
            // A queue that already holds one has a retry on its way, which acts on this one in its turn.
            waiting.addLast(crossing);
            return;
        }
        Deque<Pending> crossings = new ArrayDeque<>();
        crossings.addLast(crossing);
        actOnAgreed(playerId, crossings);
    }

    /**
     * Whether {@code crossing} goes the same way as the crossing of its place before it: the last
     * one still queued, or else the last one acted on.
     */
    private boolean repeatsTheOneBefore(@NotNull UUID playerId, @NotNull Pending crossing) {
        Optional<Boolean> before = Optional.ofNullable(pending.get(playerId))
                .flatMap(crossings -> lastQueuedOf(crossings, crossing))
                .map(queued -> queued.entered)
                .or(() -> Optional.ofNullable(lastActedOn.getOrDefault(playerId, Map.of()).get(identity.apply(crossing.place))));
        return before.equals(Optional.of(crossing.entered));
    }

    private @NotNull Optional<Pending> lastQueuedOf(@NotNull Deque<Pending> crossings, @NotNull Pending crossing) {
        Iterator<Pending> newestFirst = crossings.descendingIterator();
        while (newestFirst.hasNext()) {
            Pending queued = newestFirst.next();
            if (queued.isOf(crossing.place)) {
                return Optional.of(queued);
            }
        }
        return Optional.empty();
    }

    /** A retry of the player's waiting crossings, a tick after one did not yet agree. */
    private void retry(@NotNull UUID playerId) {
        Deque<Pending> crossings = pending.remove(playerId);
        if (crossings != null) {
            actOnAgreed(playerId, crossings);
        }
    }

    /**
     * Acts on the player's crossings the server agrees with, oldest first, up to one that it does not
     * yet. The queue is out of {@link #pending} while it is worked on, and put back only once a retry
     * for it is on its way, so whatever is thrown, a queue there always has a retry coming.
     */
    private void actOnAgreed(@NotNull UUID playerId, @NotNull Deque<Pending> crossings) {
        Player player = plugin.getServer().getPlayer(playerId);
        if (player == null) {
            // Left meanwhile: there is no one to act for, and the tracker forgets them on quit.
            return;
        }
        while (!crossings.isEmpty()) {
            if (actOnHead(playerId, player, crossings) == Step.RETRY_SCHEDULED) {
                pending.put(playerId, crossings);
                return;
            }
        }
    }

    /** What became of the player's oldest crossing. */
    private enum Step {
        /** Acted on or dropped: the next one can be looked at. */
        CONTINUE,
        /** Not agreed yet: a retry is on its way. */
        RETRY_SCHEDULED
    }

    /** Acts on, or drops, the player's oldest crossing, or schedules a retry for it. */
    private @NotNull Step actOnHead(@NotNull UUID playerId, @NotNull Player player, @NotNull Deque<Pending> crossings) {
        Pending head = crossings.getFirst();
        try {
            if (serverHasInside.test(player, head.place) == head.entered) {
                crossings.removeFirst();
                // Noted before it is acted on: a repeat of a crossing whose work failed is not acted on again.
                lastActedOn.computeIfAbsent(playerId, _ -> new HashMap<>()).put(identity.apply(head.place), head.entered);
                crossed.crossed(player, head.place, head.entered);
            } else if (dropUndone(crossings, head)) {
                // Out and back again before the server moved them: no crossing at all.
                return Step.CONTINUE;
            } else if (head.ticksWaited < TICKS_TO_AGREE) {
                head.ticksWaited++;
                plugin.getServer().getScheduler().runTaskLater(plugin, (Runnable) () -> retry(playerId), 1L);
                return Step.RETRY_SCHEDULED;
            } else {
                // The server never made this move: corrected, or sent back.
                crossings.removeFirst();
                tracker.track(playerId, player.getWorld().getUID(), Positions.of(player).toVector());
            }
        } catch (RuntimeException failure) {
            // By reference: the head may already be off the queue, and the next one is not to go with it.
            crossings.removeIf(queued -> queued == head);
            StyledLog.error(logger, LOG_PREFIX, "Could not act on " + player.getName() + "'s crossing "
                    + (head.entered ? "into" : "out of") + " a place; their later crossings go on", failure);
        }
        return Step.CONTINUE;
    }

    /**
     * Drops {@code head} and the later crossing that undoes it, when one is queued: a step out of a
     * place and back in, or in and back out, that the server never saw as a crossing.
     */
    private boolean dropUndone(@NotNull Deque<Pending> crossings, @NotNull Pending head) {
        Iterator<Pending> later = crossings.iterator();
        later.next();
        while (later.hasNext()) {
            if (later.next().undoes(head)) {
                later.remove();
                crossings.removeFirst();
                return true;
            }
        }
        return false;
    }
}
