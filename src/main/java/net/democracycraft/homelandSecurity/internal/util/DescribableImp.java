package net.democracycraft.homelandSecurity.internal.util;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

public record DescribableImp(Component name, Component description) implements Describable {

    @Nullable
    @Override
    public Component description() {
        return description;
    }

    @Nullable
    @Override
    public Component name() {
        return name;
    }
}
