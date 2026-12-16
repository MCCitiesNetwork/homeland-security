package com.minecraftcitiesnetwork.homelandsecurity.api.data;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Calendar;

public record DateDto(int day, int month, int year) implements Dto {

    @Contract("-> new")
    public static @NotNull DateDto now(){
        Calendar calendar = Calendar.getInstance();
        int day = calendar.get(Calendar.DAY_OF_MONTH);
        int month = calendar.get(Calendar.MONTH) + 1;
        int year = calendar.get(Calendar.YEAR);

        return new DateDto(day, month, year);
    }
}
