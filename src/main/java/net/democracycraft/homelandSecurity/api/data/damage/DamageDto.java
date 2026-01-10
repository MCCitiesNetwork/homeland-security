package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface DamageDto extends Dto {

    @NotNull UUID getUniqueIdentifier();

    @NotNull TimestampDto getTimestamp();

    @NotNull UUID getVictimUniqueIdentifier();

    @NotNull LocationDto getLocation();

    boolean wasHit();

    double getDamage();

    boolean wasLethal();
}
