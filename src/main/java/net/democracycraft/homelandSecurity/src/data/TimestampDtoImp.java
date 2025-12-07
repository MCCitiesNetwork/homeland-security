package net.democracycraft.homelandSecurity.src.data;


import net.democracycraft.homelandSecurity.api.data.DateDto;
import net.democracycraft.homelandSecurity.api.data.TimeDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;

public record TimestampDtoImp(DateDto date, TimeDto time) implements TimestampDto {
}
