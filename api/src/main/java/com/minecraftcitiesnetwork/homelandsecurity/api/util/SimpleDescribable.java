package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

public class SimpleDescribable implements Describable {

    private final @NotNull Component name;
    private final @NotNull Component description;

    public SimpleDescribable(@NotNull Component name, @NotNull Component description){
        this.name = name;
        this.description = description;
    }

    @Override
    public @NotNull Component description() {
        return description;
    }

    @Override
    public @NotNull Component name() {
        return name;
    }
}
