package com.minecraftcitiesnetwork.homelandsecurity.minigame.clue;

import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Which of a scene's clues nobody can walk to, and therefore which ones the search has to hand the
 * detective outright.
 * <p>
 * The whole decision lives here, away from packets and inventories, because it is the part that can
 * be wrong in a way nobody notices: granting too few leaves the search unwinnable, and granting too
 * many empties a perfectly good crime scene into somebody's inventory.
 */
final class UnreachableClues {

    private UnreachableClues() {
    }

    /**
     * The clues whose burial spot is missing from the reachability answer.
     *
     * @param placements where each clue actually ended up in the world, by clue id
     * @param reachable  the spots a detective can walk to
     * @return the ids to hand over, in the order they were placed
     */
    static @NotNull Set<UUID> unreachable(
            @NotNull Map<UUID, Location> placements,
            @NotNull Collection<Location> reachable
    ) {
        Set<BlockKey> walkable = new HashSet<>();
        for (Location location : reachable) {
            walkable.add(BlockKey.of(location));
        }

        Set<UUID> unreachableClueIds = new LinkedHashSet<>();
        for (Map.Entry<UUID, Location> placement : placements.entrySet()) {
            if (!walkable.contains(BlockKey.of(placement.getValue()))) {
                unreachableClueIds.add(placement.getKey());
            }
        }
        return unreachableClueIds;
    }

    /**
     * The clues to hand over when the check did not answer at all.
     * <p>
     * No answer is not the same as an answer of 'none reachable'. A verifier that threw, timed
     * out or refused knows nothing about this scene, and acting on that would turn the safety
     * net into a new way for a search to break - every clue in the detective's pocket and an
     * empty scene, from one slow tick.
     *
     * @return no ids
     */
    static @NotNull Set<UUID> unreachableWithoutAnswer() {
        return Set.of();
    }

    /**
     * What to grant once the reachability check has ended, chosen from how it ended.
     * <p>
     * A real answer grants the clues missing from it, worked out only when the supplier is asked, since
     * that reads each spot's world on the main thread. A check that failed, timed out or was cancelled
     * grants nothing. {@code onFailure} hears every failure except a cancellation, which is the plugin
     * stopping and no failure of the check.
     *
     * @param placements where each clue actually ended up in the world, by clue id
     * @param checked    the check, already limited in time
     * @param onFailure  told of a failure or timeout
     */
    static @NotNull CompletableFuture<Supplier<Set<UUID>>> grantsFrom(
            @NotNull Map<UUID, Location> placements,
            @NotNull CompletableFuture<Set<Location>> checked,
            @NotNull Consumer<Throwable> onFailure
    ) {
        return checked.handle((reachable, failure) -> {
            if (failure == null) {
                // A verifier that answers with nothing at all has told us nothing.
                return reachable == null ? UnreachableClues::unreachableWithoutAnswer : () -> unreachable(placements, reachable);
            }
            Throwable cause = Failures.unwrap(failure);
            if (!(cause instanceof CancellationException)) {
                onFailure.accept(cause);
            }
            return UnreachableClues::unreachableWithoutAnswer;
        });
    }

    /**
     * The clues the scene never buried anywhere.
     * <p>
     * Out of reach in the plainest way there is. A run counts every one of the case's clues towards
     * the total the detective has to find, but the scene only ever buries the ones it found ground
     * for - and when a body is airborne, sealed in, or over terrain nothing can be dug into, that can
     * be some of them or all of them. The detective is then hunting for evidence that is in no block
     * in the world, with no way to tell that apart from not having looked hard enough, and the search
     * cannot be completed even in principle.
     * <p>
     * Unlike {@link #unreachable}, this needs no verifier and cannot be wrong about the world: a clue
     * with no burial spot at all is missing whatever the terrain around it looks like.
     *
     * @param trackedClueIds   every clue this run asks for, in the order it asks for them
     * @param collectedClueIds the ones already in the detective's hands
     * @param placedClueIds    the ones the scene did bury somewhere
     * @return the ids to hand over, in tracking order
     */
    static @NotNull Set<UUID> unplaced(
            @NotNull Collection<UUID> trackedClueIds,
            @NotNull Collection<UUID> collectedClueIds,
            @NotNull Collection<UUID> placedClueIds
    ) {
        Set<UUID> collected = Set.copyOf(collectedClueIds);
        Set<UUID> placed = Set.copyOf(placedClueIds);

        Set<UUID> owed = new LinkedHashSet<>();
        for (UUID trackedClueId : trackedClueIds) {
            if (!collected.contains(trackedClueId) && !placed.contains(trackedClueId)) {
                owed.add(trackedClueId);
            }
        }
        return owed;
    }

    /**
     * A burial spot's identity: the block, and nothing else.
     * <p>
     * Never {@link Location} equality, which also compares yaw and pitch - and the scene stamps the
     * crime location's yaw and pitch onto every spot it picks. An answer that hands back the same
     * blocks in any normalised form would then match nothing, and every clue on the scene would read
     * as unreachable.
     */
    private record BlockKey(@NotNull Optional<UUID> world, int x, int y, int z) {

        static @NotNull BlockKey of(@NotNull Location location) {
            World world = location.getWorld();
            return new BlockKey(
                    Optional.ofNullable(world).map(World::getUID),
                    location.getBlockX(),
                    location.getBlockY(),
                    location.getBlockZ()
            );
        }
    }
}
