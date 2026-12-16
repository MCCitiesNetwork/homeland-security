package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameState;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Implementation of the MinigameManager.
 */
public class MinigameManagerImp implements MinigameManager {

    private final @NotNull Map<UUID, Minigame> minigamesById = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, Minigame> minigamesByPlayer = new ConcurrentHashMap<>();

    @Override
    public void registerMinigame(@NotNull Minigame minigame) {
        Objects.requireNonNull(minigame, "minigame");
        minigamesById.put(minigame.uniqueIdentifier(), minigame);
        minigamesByPlayer.put(minigame.player().getUniqueId(), minigame);
    }

    @Override
    public void unregisterMinigame(@NotNull Minigame minigame) {
        Objects.requireNonNull(minigame, "minigame");
        minigamesById.remove(minigame.uniqueIdentifier());
        minigamesByPlayer.remove(minigame.player().getUniqueId());
    }

    @Override
    public @NotNull Optional<Minigame> getMinigame(@NotNull UUID uniqueIdentifier) {
        Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        return Optional.ofNullable(minigamesById.get(uniqueIdentifier));
    }

    @Override
    public @NotNull Optional<Minigame> getMinigameByPlayer(@NotNull Player player) {
        Objects.requireNonNull(player, "player");
        return Optional.ofNullable(minigamesByPlayer.get(player.getUniqueId()));
    }

    @Override
    public @NotNull Optional<Minigame> getMinigameByPlayer(@NotNull UUID playerUniqueIdentifier) {
        Objects.requireNonNull(playerUniqueIdentifier, "playerUniqueIdentifier");
        return Optional.ofNullable(minigamesByPlayer.get(playerUniqueIdentifier));
    }

    @Override
    public @NotNull Collection<Minigame> allMinigames() {
        return Collections.unmodifiableCollection(minigamesById.values());
    }

    @Override
    public @NotNull Collection<Minigame> getMinigamesByState(@NotNull MinigameState state) {
        Objects.requireNonNull(state, "state");
        return minigamesById.values().stream()
                .filter(m -> m.state() == state)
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
            if (minigame.state() == MinigameState.RUNNING) {
                minigame.pause();
            }
        }
    }

    @Override
    public void resumeAll() {
        for (Minigame minigame : minigamesById.values()) {
            if (minigame.state() == MinigameState.PAUSED) {
                minigame.resume();
            }
        }
    }

    @Override
    public void cancelAll() {
        List<Minigame> toCancel = new ArrayList<>(minigamesById.values());
        for (Minigame minigame : toCancel) {
            if (minigame.state() == MinigameState.RUNNING || minigame.state() == MinigameState.PAUSED) {
                minigame.cancel();
            }
        }
    }
}
