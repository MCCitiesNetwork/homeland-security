package net.democracycraft.homelandSecurity.internal.gameplay.replay;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * One viewer inside a replay, as the manager remembers them: everything needed to put the player
 * back exactly where the command found them. The in-memory twin of the persisted session row -
 * the row survives a restart, this does not.
 *
 * @param viewerUniqueIdentifier the watching player
 * @param investigationUniqueIdentifier the case being replayed
 * @param originalLocation where the viewer stood before joining
 * @param originalGameMode the gamemode the viewer had before joining, restored on every exit path
 * @param startedAtEpochMs when the viewer joined, epoch milliseconds
 */
public record ReplayViewerSession(
        @NotNull UUID viewerUniqueIdentifier,
        @NotNull UUID investigationUniqueIdentifier,
        @NotNull Location originalLocation,
        @NotNull GameMode originalGameMode,
        long startedAtEpochMs
) {
}
