package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.DamageManager;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

public interface FightDto extends Dto {

    @NotNull TimestampDto getFightStart();

    @NotNull TimestampDto getFightEnd();

    @NotNull Collection<AttackDto> getAttacks();

    /**
     * @return manager for efficient typed damage queries (class/superclass/interface).
     */
    @NotNull DamageManager getDamageManager();

    @NotNull Collection<UUID> getInvolvedPlayers();

    @NotNull UUID getFightUniqueIdentifier();
}
