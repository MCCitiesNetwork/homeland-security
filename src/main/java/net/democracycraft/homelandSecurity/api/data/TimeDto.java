package net.democracycraft.homelandSecurity.api.data;

import net.democracycraft.homelandSecurity.internal.data.TimeDtoImp;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NonNull;

import java.util.Calendar;

public interface TimeDto extends Dto{

    int hour();

    int minute();

    int second();

    @Contract("-> new")
    static @NonNull TimeDto now(){
        Calendar calendar = Calendar.getInstance();

        int minute = calendar.get(Calendar.MINUTE);
        int second = calendar.get(Calendar.SECOND);
        int hour = calendar.get(Calendar.HOUR_OF_DAY);

        return new TimeDtoImp(minute,second,hour);
    }
}
