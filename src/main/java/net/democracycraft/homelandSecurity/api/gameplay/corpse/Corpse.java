package net.democracycraft.homelandSecurity.api.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.OwnedClue;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public interface Corpse<CorpseDataType extends CorpseDto> extends OwnedClue<CorpseDataType> {

    @NotNull TimestampDto getTimeOfDeath();

    void spawn(@NotNull Player player);

    void despawn(@NotNull Player player);

    void destroy();
}
