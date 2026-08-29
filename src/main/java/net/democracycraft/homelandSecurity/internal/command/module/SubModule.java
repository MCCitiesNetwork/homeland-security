package net.democracycraft.homelandSecurity.internal.command.module;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Sub-module interface for nested command structures.
 * <p>
 * Similar to {@link CommandModule}
 * but designed for nested command structures under parent modules.
 */
public interface SubModule {

    /**
     * Gets the name of this sub-module (used as the sub-command).
     */
    @NotNull String getName();

    /**
     * Gets the minimum number of arguments required (excluding the sub-module name).
     */
    int getMinArgs();

    /**
     * Gets tab completions for this sub-module.
     *
     * @param sender the command sender
     * @param args the arguments (excluding the sub-module name)
     * @return list of completions
     */
    @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args);

    /**
     * Executes this sub-module's command.
     *
     * @param sender the command sender
     * @param args the arguments (excluding the sub-module name)
     * @return true if successful
     */
    boolean execute(@NotNull CommandSender sender, @NotNull String[] args);

    /**
     * Gets the permission required for this sub-module.
     */
    @NotNull String getPermission();

    /**
     * What this sub-command does, as a component, for user-facing surfaces like the help screen.
     */
    default @NotNull Component getDescription() {
        return Component.empty();
    }

    /**
     * The sub-command's describable identity, mirroring
     * {@link CommandModule#getDescribable()}: keyed under the plugin namespace, named after the
     * literal subcommand, described by {@link #getDescription()}.
     */
    default @NotNull KeyedDescribable getDescribable() {
        return KeyedDescribable.of(
                new NamespacedKey("homelandsecurity", getName().toLowerCase()),
                Describable.of(Component.text(getName()), getDescription())
        );
    }
}
