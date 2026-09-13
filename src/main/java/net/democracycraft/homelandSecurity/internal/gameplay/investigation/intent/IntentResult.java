package net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * What the worker found for one shot: the players it passed close to, nearest first. Handed back
 * to the main thread, which picks one with {@link ShotIntent#choose} against the fight state the
 * worker is not allowed to read.
 *
 * @param shot          the shot as it was submitted
 * @param snapshotTick  the tick of the snapshot it was judged against
 */
public record IntentResult(@NotNull ShotSegment shot, long snapshotTick, @NotNull List<NearMiss> candidates) {
}
