package net.democracycraft.homelandSecurity.src.gameplay.corpse;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import org.bukkit.Location;

import java.time.Instant;
import java.util.UUID;

public abstract class CorpseImp<CorpseDataType extends CorpseDto> implements Corpse<CorpseDataType> {

    private final UUID uuid;

    private final TimestampDto timestamp;

    private final Location location;

    public CorpseImp(UUID uuid, TimestampDto timestamp, Location location) {
        this.uuid = uuid;
        this.timestamp = timestamp;
        this.location = location;
    }

    public CorpseImp(Location location) {
        this.location = location;
        this.timestamp = TimestampDto.now();
        this.uuid = UUID.randomUUID();
    }

    @Override
    public UUID getUniqueIdentifier() {
        return uuid;
    }

    @Override
    public TimestampDto getTimeOfDeath() {
        return timestamp;
    }

    @Override
    public Location getLocation() {
        return location;
    }




}
