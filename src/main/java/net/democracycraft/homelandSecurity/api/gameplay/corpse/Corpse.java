package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import org.bukkit.entity.Player;

public interface Corpse<CorpseDataType extends CorpseDto> extends Clue<CorpseDataType> {

    TimestampDto getTimeOfDeath();

    void spawn(Player player);

    void despawn(Player player);
}
