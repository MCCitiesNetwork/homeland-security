package net.democracycraft.homelandSecurity.src.util;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.kyori.adventure.text.Component;

public record DescribableImp(Component name, Component description) implements Describable {

    @Override
    public Component description() {
        return null;
    }

    @Override
    public Component name() {
        return null;
    }
}
