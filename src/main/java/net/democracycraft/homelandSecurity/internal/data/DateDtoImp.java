package net.democracycraft.homelandSecurity.internal.data;

import net.democracycraft.homelandSecurity.api.data.DateDto;

public record DateDtoImp(int day, int month, int year) implements DateDto {
}
