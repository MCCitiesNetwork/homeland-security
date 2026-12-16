package com.minecraftcitiesnetwork.homelandsecurity.api.data;

import org.jetbrains.annotations.NotNull;

public interface DtoMutable<DataType extends Dto> {

    @NotNull DataType toDto();

}
