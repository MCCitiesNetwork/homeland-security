package net.democracycraft.homelandSecurity.api.data;


import net.democracycraft.homelandSecurity.internal.data.DateDtoImp;
import net.democracycraft.homelandSecurity.internal.data.TimeDtoImp;
import net.democracycraft.homelandSecurity.internal.data.TimestampDtoImp;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;


public interface TimestampDto extends Dto{

    DateDto date();

    TimeDto time();

    long toEpochMilliUtc();

    static TimestampDto now(){
        return new TimestampDtoImp(DateDto.now(), TimeDto.now());
    }

    static TimestampDto of(long epochMilli){
        LocalDateTime ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMilli), ZoneOffset.UTC);
        return new TimestampDtoImp(
                new DateDtoImp(ldt.getYear(), ldt.getMonthValue(), ldt.getDayOfMonth()),
                new TimeDtoImp(ldt.getHour(), ldt.getMinute(), ldt.getSecond())
        );
    }
}
