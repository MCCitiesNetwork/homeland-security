package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.OwnedClue;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public interface Corpse<CorpseDataType extends CorpseDto> extends OwnedClue<CorpseDataType> {

    @NotNull TimestampDto timeOfDeath();

    void spawn(@NotNull Player player);

    void despawn(@NotNull Player player);

    void destroy();
}
