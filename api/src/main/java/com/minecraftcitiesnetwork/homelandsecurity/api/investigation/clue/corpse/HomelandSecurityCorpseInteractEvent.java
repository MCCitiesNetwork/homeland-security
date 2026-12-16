package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityPlayerEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public class HomelandSecurityCorpseInteractEvent extends HomelandSecurityPlayerEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull MurderInvestigation investigation;

    public HomelandSecurityCorpseInteractEvent(@NotNull Player player, @NotNull MurderInvestigation investigation) {
        super(player);
        this.investigation = investigation;
    }

    public @NotNull Corpse<?> corpse() {
        return investigation.corpse();
    }

    public @NotNull MurderInvestigation investigation() {
        return investigation;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
