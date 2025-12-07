package net.democracycraft.homelandSecurity.api.gameplay.death.cause;

import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.event.entity.PlayerDeathEvent;

public interface DeathCause {

    Boolean isCause(PlayerDeathEvent deathEvent);

    KeyedDescribable getKeyedDescribable();
}
