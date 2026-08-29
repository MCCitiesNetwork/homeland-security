package net.democracycraft.homelandSecurity.internal.gameplay.record;

import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerJailedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerReleasedEvent;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Manages the jail history for a specific criminal record.
 */
public class JailHistoryManager {

    private final UUID ownerUniqueIdentifier;
    private final List<JailHistoryDto> jailHistory;
    private @Nullable PlayerRecordManager playerRecordManager;

    public JailHistoryManager(@NotNull UUID ownerUniqueIdentifier) {
        this.ownerUniqueIdentifier = ownerUniqueIdentifier;
        this.jailHistory = new ArrayList<>();
    }

    public JailHistoryManager(
            @NotNull UUID ownerUniqueIdentifier,
            @NotNull Collection<JailHistoryDto> history
    ) {
        this.ownerUniqueIdentifier = ownerUniqueIdentifier;
        this.jailHistory = new ArrayList<>(history);
    }

    /**
     * Sets the PlayerRecordManager for persisting history entries.
     *
     * @param playerRecordManager the manager to use for persistence
     */
    public void setPlayerRecordManager(@Nullable PlayerRecordManager playerRecordManager) {
        this.playerRecordManager = playerRecordManager;
    }

    /**
     * Records a jail event, adds it to the history, and fires the PlayerJailedEvent.
     */
    public @NotNull JailHistoryDto  recordJail(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @Nullable String metadata,
            @NotNull Player player,
            @NotNull Region region
    ) {
        JailHistoryDto entry = JailHistoryDto.createJail(
                ownerUniqueIdentifier,
                actorIdentifier,
                reason,
                jailRegionIdentifier,
                sentenceLengthMs,
                metadata
        );

        jailHistory.add(entry);

        // Fire the event
        new PlayerJailedEvent(entry, player, region).callEvent();

        return entry;
    }

    /**
     * Records a release event, adds it to the history, and fires the PlayerReleasedEvent.
     */
    public @NotNull JailHistoryDto recordRelease(
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String jailRegionIdentifier,
            long sentenceLengthMs,
            @Nullable String metadata,
            @NotNull OfflinePlayer player
    ) {
        JailHistoryDto entry = JailHistoryDto.createRelease(
                ownerUniqueIdentifier,
                actorIdentifier,
                reason,
                jailRegionIdentifier,
                sentenceLengthMs,
                metadata
        );

        jailHistory.add(entry);

        // Fire the event
        new PlayerReleasedEvent(entry, player).callEvent();

        return entry;
    }

    /**
     * Gets the unmodifiable collection of jail history entries.
     * * @return the jail history
     */
    public @NotNull Collection<JailHistoryDto> getJailHistory() {
        return Collections.unmodifiableList(jailHistory);
    }
}