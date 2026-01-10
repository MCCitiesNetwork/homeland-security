package net.democracycraft.homelandSecurity.api.gameplay.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.DtoMutable;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.Location;

import java.util.UUID;

public interface Clue<ClueDataType extends ClueDto> extends DtoMutable<ClueDataType> {

    UUID getUniqueIdentifier();

    KeyedDescribable getKeyedDescribable();

    Location getLocation();

    UUID getInvestigationUniqueIdentifier();
}
