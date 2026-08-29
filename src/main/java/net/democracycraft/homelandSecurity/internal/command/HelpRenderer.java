package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.data.config.game.HelpConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Renders a help screen from the shared {@link HelpConfig} templates - the same renderer serves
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

    public static void render(
            @NotNull CommandSender sender,
            @Nullable HelpConfig config,
            @NotNull String parentCommand,
            @NotNull List<HelpEntry> entries
    ) {
        Map<String, String> screenPlaceholders = Map.of("%command%", parentCommand);

        if (entries.isEmpty()) {
            Component noCommands = config != null ? config.getNoCommands(screenPlaceholders) : null;
            sender.sendMessage(noCommands != null ? noCommands
                    : Component.text("You don't have permission to use any " + parentCommand + " command.", NamedTextColor.RED));
            return;
        }

        Component header = config != null ? config.getHeader(screenPlaceholders) : null;
        sender.sendMessage(header != null ? header
                : Component.text("--- " + parentCommand + " commands ---", NamedTextColor.GOLD));

        for (HelpEntry entry : entries) {
            Map<String, String> linePlaceholders = Map.of(
                    "%command%", entry.fullCommand(),
                    "%permission%", entry.permissionDisplay()
            );
            Component line = config != null
                    ? config.getLine(linePlaceholders, entry.describable().getName(), entry.describable().getDescription())
                    : null;
            sender.sendMessage(line != null ? line : defaultLine(entry));
        }

        Component footer = config != null ? config.getFooter(screenPlaceholders) : null;
        if (footer != null) {
            sender.sendMessage(footer);
        }
    }

    private static @NotNull Component defaultLine(@NotNull HelpEntry entry) {
        return Component.text()
                .append(Component.text(entry.fullCommand(), NamedTextColor.YELLOW))
                .append(Component.text(" - ", NamedTextColor.DARK_GRAY))
                .append(entry.describable().getDescription().colorIfAbsent(NamedTextColor.GRAY))
                .build();
    }
}
