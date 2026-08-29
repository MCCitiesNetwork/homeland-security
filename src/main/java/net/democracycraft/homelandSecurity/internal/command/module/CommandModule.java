package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface CommandModule {

    @NotNull String getName();

    int getMinArgs();

    @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args);

    boolean execute(@NotNull CommandSender sender, @NotNull String[] args);

    @NotNull List<String> getPermissions();

    /**
     * What this command does, as a component, for user-facing surfaces like the help screen.
     * Modules override this one method; the describable identity is assembled by
     * {@link #getDescribable()}.
     */
    default @NotNull Component getDescription() {
        return Component.empty();
    }

    /**
     * The command's describable identity: keyed by its name under the plugin namespace, named
     * after the literal subcommand, described by {@link #getDescription()}.
     * <p>
     * The command name itself stays a plain string ({@link #getName()} is the dispatch token), so
     * the describable is composed rather than inherited - {@code Describable#getName()} returns a
     * component and would collide with the dispatch name otherwise.
     */
    default @NotNull KeyedDescribable getDescribable() {
        return KeyedDescribable.of(
                new NamespacedKey("homelandsecurity", getName().toLowerCase()),
                Describable.of(Component.text(getName()), getDescription())
        );
    }

}
