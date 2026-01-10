package net.democracycraft.homelandSecurity.api.gameplay.roles;

import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface Attacker extends CrimeRole {

    @NotNull List<DamageDto> attacks();

}
