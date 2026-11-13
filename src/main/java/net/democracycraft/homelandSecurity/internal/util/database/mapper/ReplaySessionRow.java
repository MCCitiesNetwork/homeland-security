package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One viewer inside a replay: everything needed to put them back where the command found them.
 * <p>
 * Replays are not persisted - this row is not the replay, it is the restore guarantee. It is
 * written before the viewer is moved and deleted only after they are restored, so a disconnection
 * or a server shutdown mid-replay always leaves a row behind for the join-side restore to find.
 */
public record ReplaySessionRow(
        @NotNull UUID viewerUniqueIdentifier,
        @NotNull UUID investigationUniqueIdentifier,
        @NotNull UUID worldUniqueIdentifier,
        double x,
        double y,
        double z,
        double yaw,
        double pitch,
        @NotNull String originalGamemode,
        long startedAtEpochMs
) {
}
