package net.democracycraft.homelandSecurity.internal.util;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public class DescribableImp implements Describable {

    private final Component name;
    private final Component description;

    public DescribableImp(@NotNull Component name, Component description){
        this.name = name;
        this.description = description;
    }

    @Override
    public @NonNull Component getDescription() {
        return description;
    }

    @Override
    public @NonNull Component getName() {
        return name;
    }
}
