package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.CorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.OwnedClueImp;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleKeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public abstract class CorpseImp<CorpseDataType extends CorpseDto> extends OwnedClueImp<CorpseDataType> implements Corpse<CorpseDataType> {


    protected final @NotNull TimestampDto timestamp;


    public CorpseImp(@NotNull UUID investigationUniqueIdentifier, @NotNull UUID uuid, @NotNull UUID entityUniqueIdentifier,
            @NotNull TimestampDto timestamp, @NotNull Location location) {
        super(
                uuid,
                entityUniqueIdentifier,
                new SimpleKeyedDescribable(HomelandSecurityNamespacedKey.CORPSE.key(),
                        new SimpleDescribable(Component.text("Corpse"), Component.text("A deceased individual."))),
                location,
                investigationUniqueIdentifier
        );
        this.timestamp = timestamp;
    }

    public CorpseImp(@NotNull UUID investigationUniqueIdentifier, @NotNull UUID entityUniqueIdentifier, @NotNull UUID uuid, @NotNull Location location) {
        super(
                uuid,
                entityUniqueIdentifier,
                new SimpleKeyedDescribable(HomelandSecurityNamespacedKey.CORPSE.key(),
                        new SimpleDescribable(Component.text("Corpse"), Component.text("A deceased individual."))),
                location,
                investigationUniqueIdentifier
        );
        this.timestamp = TimestampDto.now();
    }


    @Override
    public @NotNull TimestampDto timeOfDeath() {
        return timestamp;
    }

}
