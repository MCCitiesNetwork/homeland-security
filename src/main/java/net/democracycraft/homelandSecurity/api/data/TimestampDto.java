package net.democracycraft.homelandSecurity.api.data;


import net.democracycraft.homelandSecurity.src.data.TimestampDtoImp;


public interface TimestampDto extends Dto{

    DateDto date();

    TimeDto time();

    static TimestampDto now(){
        return new TimestampDtoImp(DateDto.now(), TimeDto.now());
    }
}
