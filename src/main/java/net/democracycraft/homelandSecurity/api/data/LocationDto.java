package net.democracycraft.homelandSecurity.api.data;

import net.democracycraft.homelandSecurity.src.data.LocationDtoImp;
import org.bukkit.Location;

import java.util.UUID;

public interface LocationDto extends Dto {
    double x();

    double y();

    double z();

    UUID world();

    static LocationDto of(Location location) {
        return new LocationDtoImp(location.getX(), location.getY(), location.getZ(), location.getWorld().getUID());
    }
}
