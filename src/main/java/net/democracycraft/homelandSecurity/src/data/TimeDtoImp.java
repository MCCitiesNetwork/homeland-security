package net.democracycraft.homelandSecurity.src.data;

import net.democracycraft.homelandSecurity.api.data.TimeDto;

public record TimeDtoImp(int hour, int minute, int second) implements TimeDto {
}
