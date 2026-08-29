package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailProcessingManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingEntry;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class JailProcessingManagerImp implements JailProcessingManager {

    private final @NotNull HomelandSecurity homelandSecurity;

    private final @NotNull Map<UUID, JailingEntry> jailingEntries; // <processedPlayer, entry>

    public JailProcessingManagerImp(@NotNull HomelandSecurity homelandSecurity) {
        this.homelandSecurity = homelandSecurity;
        this.jailingEntries = new ConcurrentHashMap<>();
    }

    @Override
    public void startProcessing(@NotNull JailingEntry entry) {
        // No teleport: suspects are walked to the room now - processing begins the moment a wanted,
        // cuffed player arrives with somebody allowed to jail, and from then on the escape listener
        // keeps them from leaving. The entry is the custody record the disconnect flow reads.
        jailingEntries.put(entry.processed().getUniqueId(), entry);
    }

    @Override
    public @NotNull java.util.Optional<JailingEntry> getProcessingEntry(@NotNull UUID processedUniqueIdentifier) {
        return Optional.ofNullable(jailingEntries.get(processedUniqueIdentifier));
    }

    @Override
    public void stopProcessing(@NotNull Player processed) {
        jailingEntries.remove(processed.getUniqueId());
    }

    @Override
    public boolean isBeingProcessed(@NotNull Player processed) {
        return jailingEntries.containsKey(processed.getUniqueId());
    }
}
