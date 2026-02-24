package net.democracycraft.homelandSecurity.api.gameplay.engine.events.corpse;

import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public class HomelandSecurityCorpseInteractEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final MurderInvestigation investigation;

    public HomelandSecurityCorpseInteractEvent(@NotNull Player player, @NotNull MurderInvestigation investigation) {
        super(player);
        this.investigation = investigation;
    }

    public Corpse<?> getCorpse() {
        return investigation.getCorpse();
    }

    public MurderInvestigation getInvestigation() {
        return investigation;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
