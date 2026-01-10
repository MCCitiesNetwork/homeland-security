package net.democracycraft.homelandSecurity.api.gameplay.roles;

import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface MurderRole extends Attacker{

    /**
     * @return attacks received/recorded for this victim.
     */
    @NotNull List<DamageDto> attacks();
}
