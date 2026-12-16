package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.mojang.brigadier.Command;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.Describable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /hs help} - every command the sender is allowed to use, one configured line each.
 * <p>
 * The lines are the ones each command class gave {@link CommandRegistration} beside its branch of
 * the tree, so a command added tomorrow shows up when its class says what it does. A line is shown
 * to whoever its command would let through, by the same permissions, and a command only a player
 * can use is not shown to the console.
 * <p>
 * The presentation does not change - {@link HelpRenderer} and {@code help-config.yml} still decide
 * how a line looks, so operators keep the screen they configured.
 */
public final class HelpCommand {

    private HelpCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull CommandHost plugin) {
        // Deliberately unpermissioned, as the old help module was: the screen already shows only
        // what the reader may run, so gating it would hide the list from the very people it is
        // filtered for.
        commands.hs().then(Commands.literal("help").executes(context -> {
            show(commands, plugin, CommandArguments.sender(context));
            return Command.SINGLE_SUCCESS;
        }));
        commands.help("/hs help", "Shows every command you are allowed to use");
    }

    /** Sends the help to {@code sender}. A bare {@code /hs} from the console comes here too. */
    public static void show(@NotNull CommandRegistration commands, @NotNull CommandHost plugin, @NotNull CommandSender sender) {
        List<HelpRenderer.HelpEntry> entries = commands.helpLinesFor(sender).stream()
                .map(line -> new HelpRenderer.HelpEntry(line.usage(), describable(line), line.permissionDisplay()))
                .toList();
        String label = "/" + CommandRegistration.SHORT;
        helpConfig(plugin).ifPresentOrElse(
                config -> HelpRenderer.render(sender, config, label, entries),
                () -> HelpRenderer.render(sender, label, entries));
    }

    /**
     * The identity {@link HelpRenderer} prints: named after the words of the command, without its
     * arguments, and described by its help line.
     */
    private static @NotNull KeyedDescribable describable(@NotNull CommandRegistration.HelpLine line) {
        String name = Arrays.stream(line.usage().split(" "))
                .skip(1)
                .filter(word -> !word.startsWith("<") && !word.startsWith("["))
                .collect(Collectors.joining(" "));
        return KeyedDescribable.of(
                HomelandSecurityNamespacedKey.of(keyOf(name)),
                Describable.of(Component.text(name), Component.text(line.description())));
    }

    /**
     * A command word is free-form where a {@link NamespacedKey} is not, and a help screen must
     * not fail to draw because one command was named awkwardly.
     */
    private static @NotNull String keyOf(@NotNull String name) {
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        return key.isEmpty() ? "root" : key;
    }

    /** Empty while the configs are still loading, which the renderer draws as its plain default. */
    private static @NotNull Optional<HelpSettings> helpConfig(@NotNull CommandHost plugin) {
        try {
            return Optional.of(plugin.helpConfig());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }
}
