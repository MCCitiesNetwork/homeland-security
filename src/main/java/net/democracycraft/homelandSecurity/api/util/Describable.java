package net.democracycraft.homelandSecurity.api.util;

import net.democracycraft.homelandSecurity.internal.util.DescribableImp;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public interface Describable {
    @NotNull Component getDescription();

    @NotNull Component getName();

    @Contract(value = "_, _ -> new", pure = true)
    static @NonNull Describable of(@NotNull Component name, @NotNull Component description) {
        return new DescribableImp(name, description);
    }
}
