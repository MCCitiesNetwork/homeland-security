package net.democracycraft.homelandSecurity.internal.command.module;

import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface CommandModule {

    @NotNull String getName();

    int getMinArgs();

    @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args);

    boolean execute(@NotNull CommandSender sender, @NotNull String[] args);

    @NotNull List<String> getPermissions();

}
