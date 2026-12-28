package com.minecraftcitiesnetwork.homelandsecurity.presence;

import com.minecraftcitiesnetwork.homelandsecurity.api.presence.PresenceFilter;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Hides the players a test names from everyone but the viewers it names, as a vanish plugin does. */
public final class HidingFilter implements PresenceFilter {

    private final Set<UUID> hidden = new HashSet<>();
    private final Set<UUID> seeing = new HashSet<>();

    public void hide(@NotNull UUID player) {
        hidden.add(player);
    }

    public void show(@NotNull UUID player) {
        hidden.remove(player);
    }

    public void letSee(@NotNull UUID viewer) {
        seeing.add(viewer);
    }

    @Override
    public boolean isHidden(@NotNull UUID player) {
        return hidden.contains(player);
    }

    @Override
    public boolean canSee(@NotNull UUID viewer, @NotNull UUID target) {
        return !hidden.contains(target) || seeing.contains(viewer);
    }
}
