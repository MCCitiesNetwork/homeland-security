package net.democracycraft.homelandSecurity.api.gameplay.death.cause.registry;

import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import org.bukkit.NamespacedKey;

import java.util.List;

public interface DeathCauseRegistry {

    void registerDeathCause(DeathCause deathCause);

    void unregisterDeathCause(DeathCause deathCause);

    void unregisterDeathCause(NamespacedKey key);

    List<DeathCause> getDeathCauses();

    DeathCause getDeathCause(NamespacedKey key);
}
