package com.minecraftcitiesnetwork.homelandsecurity.api.data;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Calendar;

public record TimeDto(int hour, int minute, int second) implements Dto {

    @Contract("-> new")
    public static @NotNull TimeDto now(){
        Calendar calendar = Calendar.getInstance();

        int minute = calendar.get(Calendar.MINUTE);
        int second = calendar.get(Calendar.SECOND);
        int hour = calendar.get(Calendar.HOUR_OF_DAY);

        // In the record's own order. Passed as (minute, second, hour) once, which stored every
        // time as minute*3600 + second*60 + hour seconds past midnight: consecutive hits came out a
        // stored minute apart, an hour-long brawl read as five hours, and the real minute survived
        // only modulo 24 because toEpochMilliUtc wraps the total back into a day.
        return new TimeDto(hour, minute, second);
    }
}
