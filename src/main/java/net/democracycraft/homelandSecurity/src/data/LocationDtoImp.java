package net.democracycraft.homelandSecurity.src.data;

import net.democracycraft.homelandSecurity.api.data.LocationDto;

import java.util.UUID;

public record LocationDtoImp(double x, double y, double z, UUID world) implements LocationDto {
}
