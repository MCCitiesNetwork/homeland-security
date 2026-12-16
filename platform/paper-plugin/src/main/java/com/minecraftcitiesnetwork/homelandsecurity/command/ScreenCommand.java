package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * A command that takes no argument and only opens a screen for the player who typed it:
 * {@code /hs calls}, {@code /hs me}, {@code /hs settings}, {@code /hs debts} and {@code /hs voided}.
 * <p>
 * The screen's own {@code open} decides what the player sees, including when it is not ready yet.
 * From the console it says the players-only message.
 */
public final class ScreenCommand {

    /**
     * How a screen is opened: every screen these commands open has an {@code open} of this shape.
     *
     * @param <H> the screen's feature's view of the plugin, such as {@code RecordHost}
     */
    @FunctionalInterface
    public interface Screen<H extends DialogHost> {
        void open(@NotNull Player viewer, @NotNull H host, @NotNull MenuNavigator.Placement placement);
    }

    private ScreenCommand() {
    }

    /**
     * A command the node lets in.
     *
     * @param host           what the screen is opened with: the plugin, as the screen's feature sees it
     * @param literal        the word after {@code /hs}
     * @param permission     the node the command needs
     * @param description    what the command does, for help
     * @param playersOnlyKey the {@code messages.yml} key the console is told
     * @param screen         opens the screen
     */
    public static <H extends DialogHost> void register(
            @NotNull CommandRegistration commands,
            @NotNull H host,
            @NotNull String literal,
            @NotNull HomelandSecurityPermission permission,
            @NotNull String description,
            @NotNull String playersOnlyKey,
            @NotNull Screen<H> screen
    ) {
        registerForAny(commands, host, literal, List.of(permission), description, playersOnlyKey, screen);
    }

    /**
     * As the form above, for a screen any one of several nodes opens.
     *
     * @param permissions the nodes, any one of which is enough
     */
    public static <H extends DialogHost> void registerForAny(
            @NotNull CommandRegistration commands,
            @NotNull H host,
            @NotNull String literal,
            @NotNull Collection<HomelandSecurityPermission> permissions,
            @NotNull String description,
            @NotNull String playersOnlyKey,
            @NotNull Screen<H> screen
    ) {
        commands.hs().then(node(host, literal, playersOnlyKey, screen).requires(CommandGates.anyOf(permissions)));
        commands.help("/hs " + literal, description, permissions).playersOnly();
    }

    /**
     * A command anyone may use.
     *
     * @param host           what the screen is opened with: the plugin, as the screen's feature sees it
     * @param literal        the word after {@code /hs}
     * @param description    what the command does, for help
     * @param playersOnlyKey the {@code messages.yml} key the console is told
     * @param screen         opens the screen
     */
    public static <H extends DialogHost> void register(
            @NotNull CommandRegistration commands,
            @NotNull H host,
            @NotNull String literal,
            @NotNull String description,
            @NotNull String playersOnlyKey,
            @NotNull Screen<H> screen
    ) {
        commands.hs().then(node(host, literal, playersOnlyKey, screen));
        commands.help("/hs " + literal, description).playersOnly();
    }

    private static <H extends DialogHost> @NotNull LiteralArgumentBuilder<CommandSourceStack> node(
            @NotNull H host,
            @NotNull String literal,
            @NotNull String playersOnlyKey,
            @NotNull Screen<H> screen
    ) {
        return Commands.literal(literal).executes(context -> {
            Optional<Player> viewer = CommandPlayers.playerOrTell(CommandArguments.sender(context), playersOnlyKey);
            viewer.ifPresent(player -> screen.open(player, host, MenuNavigator.Placement.ROOT));
            return Command.SINGLE_SUCCESS;
        });
    }
}
