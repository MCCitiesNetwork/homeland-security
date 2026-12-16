package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * Renders a help screen from the shared {@link HelpSettings} templates - the same renderer serves
 * the plain and the admin help, so both look the same by construction. Entries arrive already
 * permission-filtered: this class draws, it does not gate.
 * <p>
 * Every surface has a plain built-in default, so an unfilled YAML still answers with a readable
 * help instead of silence.
 */
public final class HelpRenderer {

    /**
     * One row of a help screen.
     *
     * @param fullCommand       the complete command, e.g. {@code /hs bail}
     * @param describable       the command's identity: display name and description components
     * @param permissionDisplay the permission node(s) shown to the reader, or {@code none}
     */
    public record HelpEntry(
            @NotNull String fullCommand,
            @NotNull KeyedDescribable describable,
            @NotNull String permissionDisplay
    ) {
    }

    private HelpRenderer() {
    }

    /** Renders with the plain built-in defaults, as while the configs are still loading. */
    public static void render(
            @NotNull CommandSender sender,
            @NotNull String parentCommand,
            @NotNull List<HelpEntry> entries
    ) {
        render(sender, HelpSettings.BLANK, parentCommand, entries);
    }

    public static void render(
            @NotNull CommandSender sender,
            @NotNull HelpSettings config,
            @NotNull String parentCommand,
            @NotNull List<HelpEntry> entries
    ) {
        Map<String, String> screenPlaceholders = Map.of("%command%", parentCommand);

        if (entries.isEmpty()) {
            sender.sendMessage(config.getNoCommands(screenPlaceholders).orElseGet(() ->
                    Messages.of(MessageKeys.HELP_NO_COMMANDS, Messages.value("command", parentCommand))));
            return;
        }

        sender.sendMessage(config.getHeader(screenPlaceholders).orElseGet(() ->
                Messages.of(MessageKeys.HELP_HEADER, Messages.value("command", parentCommand))));

        for (HelpEntry entry : entries) {
            Map<String, String> linePlaceholders = Map.of(
                    "%command%", entry.fullCommand(),
                    "%permission%", entry.permissionDisplay()
            );
            sender.sendMessage(config.getLine(linePlaceholders, entry.describable().name(), entry.describable().description())
                    .orElseGet(() -> defaultLine(entry)));
        }

        config.getFooter(screenPlaceholders).ifPresent(sender::sendMessage);
    }

    private static @NotNull Component defaultLine(@NotNull HelpEntry entry) {
        return Messages.withoutPrefix(MessageKeys.HELP_LINE,
                Messages.value("command", entry.fullCommand()),
                Messages.markup("description", entry.describable().description()));
    }
}
