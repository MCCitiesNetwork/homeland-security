package net.democracycraft.homelandSecurity.api.data;


import net.democracycraft.homelandSecurity.internal.data.DateDtoImp;
import net.democracycraft.homelandSecurity.internal.data.TimeDtoImp;
import net.democracycraft.homelandSecurity.internal.data.TimestampDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;


public interface TimestampDto extends Dto{

    @NotNull DateDto date();

    @NotNull TimeDto time();

    long toEpochMilliUtc();

    @Contract(" -> new")
    static @NotNull  TimestampDto now(){
        return new TimestampDtoImp(DateDto.now(), TimeDto.now());
    }

    @Contract("_ -> new")
    static @NonNull TimestampDto of(long epochMilli){
        LocalDateTime ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMilli), ZoneOffset.UTC);
        // DateDtoImp is (day, month, year), not (year, month, day). Filled the other way round it
        // built an impossible date, toEpochMilliUtc caught the exception and returned 0, and every
        // timestamp read back out of the database came back as the epoch.
        return new TimestampDtoImp(
                new DateDtoImp(ldt.getDayOfMonth(), ldt.getMonthValue(), ldt.getYear()),
                new TimeDtoImp(ldt.getHour(), ldt.getMinute(), ldt.getSecond())
        );
    }
}
