package net.democracycraft.homelandSecurity.internal.data;


import net.democracycraft.homelandSecurity.api.data.DateDto;
import net.democracycraft.homelandSecurity.api.data.TimeDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import org.jetbrains.annotations.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;

public record TimestampDtoImp(DateDto date, TimeDto time) implements TimestampDto {

    @Override
    public long toEpochMilliUtc() {
        int year = date.year();
        int month = date.month();
        int day = date.day();

        LocalDate date;
        try {
            date = LocalDate.of(year, month, day);
        } catch (RuntimeException ex) {
            return 0L;
        }

        int hour = time.hour();
        int minute = time.minute();
        int second = time.second();

        long totalSeconds = (long) hour * 3600L + (long) minute * 60L + (long) second;
        long normalizedSeconds = Math.floorMod(totalSeconds, 24L * 3600L);

        LocalTime time = LocalTime.ofSecondOfDay(normalizedSeconds);
        LocalDateTime ldt = LocalDateTime.of(date, time);
        return ldt.toInstant(ZoneOffset.UTC).toEpochMilli();
    }
}
