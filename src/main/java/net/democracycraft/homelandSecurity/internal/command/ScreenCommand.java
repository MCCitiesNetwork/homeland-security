package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

/**
 * A command that takes no argument and opens one screen for the player who typed it, as the start
 * of a fresh trail: {@code /hs calls}, {@code /hs me}, {@code /hs settings} and {@code /hs debts}.
 * From the console it says {@code playersOnlyKey}.
 *
 * @param literal        the word after {@code /hs}
 * @param permission     the node the command needs, or null when anyone may use it
 * @param description    what the command does, for help
 * @param playersOnlyKey the {@code messages.yml} key the console is told
 * @param screen         opens the screen
 */
public record ScreenCommand(
        @NotNull HomelandSecurity plugin,
        @NotNull String literal,
        @Nullable HomelandSecurityPermission permission,
        @NotNull String description,
        @NotNull String playersOnlyKey,
        @NotNull Screen screen
) implements HomelandSecurityCommandBean.Single {

    /** How a screen is opened: every screen these commands open has an {@code open} of this shape. */
    @FunctionalInterface
    public interface Screen {
        void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin, @NotNull MenuNavigator.Placement placement);
    }

    public ScreenCommand {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(literal, "literal");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(playersOnlyKey, "playersOnlyKey");
        Objects.requireNonNull(screen, "screen");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> command = builder
                .literal(literal)
                .commandDescription(Description.of(description));
        if (permission != null) {
            command = command.permission(permission.getPermission());
        }
        return command.handler(this::open).build();
    }

    private void open(@NotNull CommandContext<Source> context) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(context.sender().source(), playersOnlyKey);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player viewer = asPlayer.get();
        screen.open(viewer, plugin, MenuNavigator.Placement.ROOT);
    }
}
