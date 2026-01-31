package net.democracycraft.homelandSecurity.internal.util;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.kyori.adventure.text.Component;
import org.jspecify.annotations.NonNull;

public record DescribableImp(Component name, Component description) implements Describable {

    @Override
    public @NonNull Component description() {
        return description;
    }

    @Override
    public @NonNull Component name() {
        return name;
    }
}
