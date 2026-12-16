package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/**
 * The name of a registered config as a command argument: completes with the registered names and
 * resolves to one whatever its case.
 */
public final class ConfigNameArgument {

    private final @NotNull CommandHost plugin;

    private ConfigNameArgument(@NotNull CommandHost plugin) {
        this.plugin = plugin;
    }

    public static @NotNull ConfigNameArgument of(@NotNull CommandHost plugin) {
        return new ConfigNameArgument(plugin);
    }

    /** The argument node, named {@code name}, completing with the registered config names. */
    public @NotNull RequiredArgumentBuilder<CommandSourceStack, String> node(@NotNull String name) {
        return Commands.argument(name, StringArgumentType.word()).suggests(CommandSuggestions.of((sender, partial) ->
                names().stream().filter(config -> config.toLowerCase(Locale.ROOT).startsWith(partial)).toList()));
    }

    /**
     * The registered name the argument {@code name} means. When it means none, whoever ran the
     * command is told so and gets nothing.
     */
    public @NotNull Optional<String> resolveOrTell(@NotNull CommandContext<CommandSourceStack> context, @NotNull String name) {
        CommandSender sender = context.getSource().getSender();
        String typed = StringArgumentType.getString(context, name);
        Optional<String> found = names().stream().filter(config -> config.equalsIgnoreCase(typed)).findFirst();
        if (found.isEmpty()) {
            Messages.send(sender, MessageKeys.ADMIN_CFG_UNKNOWN, Messages.value("config", typed));
        }
        return found;
    }

    /** Empty while configs are still registering, which reads as "nothing to complete". */
    private @NotNull List<String> names() {
        try {
            return plugin.configNames();
        } catch (RuntimeException notReady) {
            return List.of();
        }
    }
}
