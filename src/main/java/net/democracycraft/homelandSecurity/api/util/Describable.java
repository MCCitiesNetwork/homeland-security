package net.democracycraft.homelandSecurity.api.util;

import net.democracycraft.homelandSecurity.internal.util.DescribableImp;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

public interface Describable {
    @NotNull Component description();

    @NotNull Component name();

    static Describable of(@NotNull Component name, @NotNull Component description) {
        return new DescribableImp(name, description);
    }
}
