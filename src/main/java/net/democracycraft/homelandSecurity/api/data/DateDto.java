package net.democracycraft.homelandSecurity.api.data;

import net.democracycraft.homelandSecurity.internal.data.DateDtoImp;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NonNull;

import java.util.Calendar;

public interface DateDto extends Dto{

    int day();

    int month();

    int year();

    @Contract("-> new")
    static @NonNull DateDto now(){
        Calendar calendar = Calendar.getInstance();
        int day = calendar.get(Calendar.DAY_OF_MONTH);
        int month = calendar.get(Calendar.MONTH) + 1;
        int year = calendar.get(Calendar.YEAR);

        return new DateDtoImp(day, month, year);
    }
}
