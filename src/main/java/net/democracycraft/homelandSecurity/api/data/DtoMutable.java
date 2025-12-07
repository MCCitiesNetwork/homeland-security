package net.democracycraft.homelandSecurity.api.data;

public interface DtoMutable<DataType extends Dto> {

    DataType toDto();

}
