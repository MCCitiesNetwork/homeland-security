package com.minecraftcitiesnetwork.homelandsecurity.api.data;


import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;


public record TimestampDto(@NotNull DateDto date, @NotNull TimeDto time) implements Dto {

    @Contract(" -> new")
    public static @NotNull TimestampDto now(){
        return new TimestampDto(DateDto.now(), TimeDto.now());
    }

    @Contract("_ -> new")
    public static @NotNull TimestampDto of(long epochMilli){
        LocalDateTime ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMilli), ZoneOffset.UTC);
        // DateDto is (day, month, year), not (year, month, day). Filled the other way round it
        // built an impossible date, toEpochMilliUtc caught the exception and returned 0, and every
        // timestamp read back out of the database came back as the epoch.
        return new TimestampDto(
                new DateDto(ldt.getDayOfMonth(), ldt.getMonthValue(), ldt.getYear()),
                new TimeDto(ldt.getHour(), ldt.getMinute(), ldt.getSecond())
        );
    }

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
