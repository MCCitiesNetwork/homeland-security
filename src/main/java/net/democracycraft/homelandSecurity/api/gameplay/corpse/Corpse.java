package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.DtoMutable;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import org.bukkit.Location;

import java.util.UUID;

public interface Corpse<CorpseDataType extends CorpseDto> extends Clue, DtoMutable<CorpseDataType> {

    UUID getUniqueIdentifier();

    TimestampDto getTimeOfDeath();

    Location getLocation();

    void spawn();

    void despawn();
}
