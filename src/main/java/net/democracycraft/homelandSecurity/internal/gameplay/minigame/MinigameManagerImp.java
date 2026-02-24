package net.democracycraft.homelandSecurity.internal.gameplay.minigame;

import net.democracycraft.homelandSecurity.api.gameplay.minigame.Minigame;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameManager;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameState;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Implementation of the MinigameManager.
 */
public class MinigameManagerImp implements MinigameManager {

    private final Map<UUID, Minigame> minigamesById = new ConcurrentHashMap<>();
    private final Map<UUID, Minigame> minigamesByPlayer = new ConcurrentHashMap<>();

    @Override
    public void registerMinigame(@NotNull Minigame minigame) {
        Objects.requireNonNull(minigame, "minigame");
        minigamesById.put(minigame.getUniqueIdentifier(), minigame);
        minigamesByPlayer.put(minigame.getPlayer().getUniqueId(), minigame);
    }

    @Override
    public void unregisterMinigame(@NotNull Minigame minigame) {
        Objects.requireNonNull(minigame, "minigame");
        minigamesById.remove(minigame.getUniqueIdentifier());
        minigamesByPlayer.remove(minigame.getPlayer().getUniqueId());
    }

    @Override
    public @Nullable Minigame getMinigame(@NotNull UUID uniqueIdentifier) {
        Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        return minigamesById.get(uniqueIdentifier);
    }

    @Override
    public @Nullable Minigame getMinigameByPlayer(@NotNull Player player) {
        Objects.requireNonNull(player, "player");
        return minigamesByPlayer.get(player.getUniqueId());
    }

    @Override
    public @Nullable Minigame getMinigameByPlayer(@NotNull UUID playerUniqueIdentifier) {
        Objects.requireNonNull(playerUniqueIdentifier, "playerUniqueIdentifier");
        return minigamesByPlayer.get(playerUniqueIdentifier);
    }

    @Override
    public @NotNull Collection<Minigame> getAllMinigames() {
        return Collections.unmodifiableCollection(minigamesById.values());
    }

    @Override
    public @NotNull Collection<Minigame> getMinigamesByState(@NotNull MinigameState state) {
        Objects.requireNonNull(state, "state");
        return minigamesById.values().stream()
                .filter(m -> m.getState() == state)
                .collect(Collectors.toList());
    }

    @Override
    public boolean isInMinigame(@NotNull Player player) {
        Objects.requireNonNull(player, "player");
        return minigamesByPlayer.containsKey(player.getUniqueId());
    }

    @Override
    public boolean isInMinigame(@NotNull UUID playerUniqueIdentifier) {
        Objects.requireNonNull(playerUniqueIdentifier, "playerUniqueIdentifier");
        return minigamesByPlayer.containsKey(playerUniqueIdentifier);
    }

    @Override
    public void pauseAll() {
        for (Minigame minigame : minigamesById.values()) {
            if (minigame.getState() == MinigameState.RUNNING) {
                minigame.pause();
            }
        }
    }

    @Override
    public void resumeAll() {
        for (Minigame minigame : minigamesById.values()) {
            if (minigame.getState() == MinigameState.PAUSED) {
                minigame.resume();
            }
        }
    }

    @Override
    public void cancelAll() {
        List<Minigame> toCancel = new ArrayList<>(minigamesById.values());
        for (Minigame minigame : toCancel) {
            if (minigame.getState() == MinigameState.RUNNING || minigame.getState() == MinigameState.PAUSED) {
                minigame.cancel();
            }
        }
    }
}
