package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public interface Describable {
    @NotNull Component description();

    @NotNull Component name();

    @Contract(value = "_, _ -> new", pure = true)
    static @NotNull Describable of(@NotNull Component name, @NotNull Component description) {
        return new SimpleDescribable(name, description);
    }
}
