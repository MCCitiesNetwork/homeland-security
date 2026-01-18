package net.democracycraft.homelandSecurity.api.gameplay.engine.events;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public abstract class HomelandSecurityPlayerEvent extends HomelandSecurityEvent{
    protected final Player player;

    public HomelandSecurityPlayerEvent(@NotNull Player player) {
        this.player = player;
    }

    public @NotNull Player getPlayer() {
        return player;
    }
}
