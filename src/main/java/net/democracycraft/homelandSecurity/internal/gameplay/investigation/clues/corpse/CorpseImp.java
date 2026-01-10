package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.ClueImp;
import net.democracycraft.homelandSecurity.internal.util.DescribableImp;
import net.democracycraft.homelandSecurity.internal.util.KeyedDescribableImp;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public abstract class CorpseImp<CorpseDataType extends CorpseDto> extends ClueImp<CorpseDataType> implements Corpse<CorpseDataType> {


    protected final TimestampDto timestamp;


    public CorpseImp(UUID investigationUniqueIdentifier, UUID uuid, TimestampDto timestamp, Location location) {
        super(
                uuid,
                new KeyedDescribableImp(HomelandSecurityNamespacedKey.CORPSE.getKey(), new DescribableImp(Component.text("Corpse"), Component.text("A deceased individual."))),
                location,
                investigationUniqueIdentifier
        );
        this.timestamp = timestamp;
    }

    public CorpseImp(UUID investigationUniqueIdentifier, UUID uuid, Location location) {
        super(
                uuid,
                new KeyedDescribableImp(HomelandSecurityNamespacedKey.CORPSE.getKey(), new DescribableImp(Component.text("Corpse"), Component.text("A deceased individual."))),
                location,
                investigationUniqueIdentifier
        );
        this.timestamp = TimestampDto.now();
    }


    @Override
    public TimestampDto getTimeOfDeath() {
        return timestamp;
    }
}
