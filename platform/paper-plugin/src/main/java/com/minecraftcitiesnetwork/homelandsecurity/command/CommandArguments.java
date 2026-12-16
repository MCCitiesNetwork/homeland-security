package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.pluginInfrastructure.util.DurationParserUtil;
import java.util.stream.Collectors;
import java.util.Locale;
import java.util.List;
import java.util.Arrays;
import java.time.Duration;
import io.papermc.paper.command.brigadier.Commands;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Optional;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/**
 * Reads what was typed off a command context.
 * <p>
 * Brigadier has no optional arguments: a command with one is two branches, one that stops before
 * the argument and one that goes on. Both run the same handler, which asks here whether the
 * argument is there.
 */
public final class CommandArguments {

    private CommandArguments() {
    }

    /** Who ran the command. */
    public static @NotNull CommandSender sender(@NotNull CommandContext<CommandSourceStack> context) {
        return context.getSource().getSender();
    }

    /** Whether the branch that ran carries this argument. */
    public static boolean has(@NotNull CommandContext<CommandSourceStack> context, @NotNull String name) {
        return context.getNodes().stream().anyMatch(node -> node.getNode().getName().equals(name));
    }

    public static @NotNull String string(@NotNull CommandContext<CommandSourceStack> context, @NotNull String name) {
        return StringArgumentType.getString(context, name);
    }

    public static @NotNull Optional<String> optionalString(@NotNull CommandContext<CommandSourceStack> context, @NotNull String name) {
        return has(context, name) ? Optional.of(string(context, name)) : Optional.empty();
    }

    public static int integer(@NotNull CommandContext<CommandSourceStack> context, @NotNull String name) {
        return IntegerArgumentType.getInteger(context, name);
    }

    public static long longValue(@NotNull CommandContext<CommandSourceStack> context, @NotNull String name) {
        return LongArgumentType.getLong(context, name);
    }

    public static double doubleValue(@NotNull CommandContext<CommandSourceStack> context, @NotNull String name) {
        return DoubleArgumentType.getDouble(context, name);
    }

    /**
     * An argument that takes one of an enum's constants, typed in any case and completed in lower
     * case. It is a word the server parses; {@link #enumOrTell} reads it when the command runs.
     */
    public static <E extends Enum<E>> @NotNull RequiredArgumentBuilder<CommandSourceStack, String> enumNode(
            @NotNull String name, @NotNull Class<E> type) {
        List<String> words = Arrays.stream(type.getEnumConstants())
                .map(constant -> constant.name().toLowerCase(Locale.ROOT))
                .toList();
        return Commands.argument(name, StringArgumentType.word()).suggests(CommandSuggestions.words(words));
    }

    /**
     * The constant the argument {@code name} names. When it names none, whoever ran the command is
     * told what they typed and what they could have, and gets nothing.
     */
    public static <E extends Enum<E>> @NotNull Optional<E> enumOrTell(
            @NotNull CommandContext<CommandSourceStack> context, @NotNull String name, @NotNull Class<E> type) {
        String typed = string(context, name);
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equalsIgnoreCase(typed)) {
                return Optional.of(constant);
            }
        }
        Messages.send(sender(context), MessageKeys.COMMON_UNKNOWN_OPTION,
                Messages.value("input", typed),
                Messages.value("options", Arrays.stream(type.getEnumConstants())
                        .map(constant -> constant.name().toLowerCase(Locale.ROOT))
                        .collect(Collectors.joining(", "))));
        return Optional.empty();
    }

    /**
     * The length of time the argument {@code name} gives, written as {@code 30m}, {@code 2h} or
     * {@code 1d}. When it is not one, whoever ran the command is told how to write it and gets
     * nothing: a length of time is refused, never guessed at.
     */
    public static @NotNull Optional<Duration> durationOrTell(@NotNull CommandContext<CommandSourceStack> context, @NotNull String name) {
        String typed = string(context, name);
        try {
            return Optional.of(DurationParserUtil.parse(typed.strip()));
        } catch (RuntimeException notADuration) {
            Messages.send(sender(context), MessageKeys.COMMON_BAD_DURATION, Messages.value("input", typed));
            return Optional.empty();
        }
    }
}
