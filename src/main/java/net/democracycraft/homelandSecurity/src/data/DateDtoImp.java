package net.democracycraft.homelandSecurity.src.data;

import net.democracycraft.homelandSecurity.api.data.DateDto;

public record DateDtoImp(int day, int month, int year) implements DateDto {
}
