package net.democracycraft.homelandSecurity.internal.command.module;

import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Sub-module interface for nested command structures.
 * <p>
 * Similar to {@link net.democracycraft.homelandSecurity.internal.command.module.CommandModule}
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
}
