package net.democracycraft.homelandSecurity.api.gameplay.jail;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

public interface JailProcessingManager {

    void startProcessing(@NotNull JailingEntry entry);

    void stopProcessing(@NotNull Player processed);

    boolean isBeingProcessed(@NotNull Player processed);

    /**
     * The custody entry of a player being processed - who holds them and in which room. Needed by
     * the disconnect flow, which has to know the room to find a replacement officer in it.
     *
     * @param processedUniqueIdentifier the processed player
     * @return the entry, or empty when they are not being processed
     */
@NotNull Optional<JailingEntry> getProcessingEntry(@NotNull UUID processedUniqueIdentifier);

}
