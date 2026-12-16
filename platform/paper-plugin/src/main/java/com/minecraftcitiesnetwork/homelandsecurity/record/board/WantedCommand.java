package com.minecraftcitiesnetwork.homelandsecurity.record.board;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedCreateMenu;

/**
 * The wanted list and the entries behind it.
 * <ul>
 *   <li>{@code /hs wanted} - everyone currently wanted, highest level first</li>
 *   <li>{@code /hs wanted create <player>} - file a wanted entry by hand</li>
 * </ul>
 */
public final class WantedCommand {

    private static final @NotNull String TARGET = "player";

    /** What a bare {@code /wanted} does, which is also what the server's {@code /help} says of it. */
    private static final @NotNull String LIST_DESCRIPTION = "Shows everyone currently wanted";

    /**
     * The any-of gate the old module declared. Viewing and creating are checked separately against
     * their own nodes, because each denial has its own message to explain itself with.
     */
    private static final @NotNull List<HomelandSecurityPermission> WANTED = List.of(WantedBoardMenu.PERMISSION,
            HomelandSecurityPermission.WANTED_CREATE);

    private WantedCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull RecordHost plugin) {
        commands.hs().then(tree(plugin, Commands.literal("wanted")));
        tree(plugin, commands.root("wanted", LIST_DESCRIPTION));
        commands.help("/hs wanted", LIST_DESCRIPTION, WANTED).playersOnly();
        commands.help("/hs wanted create <player>", "Files a wanted entry against a player", WANTED).playersOnly();
    }

    /**
     * {@code wanted} and {@code wanted create <player>}, added to the builder given. {@code /hs wanted}
     * and the standalone {@code /wanted} are built by the same method: a shortcut that reimplements
     * what it points at drifts from it.
     */
    private static @NotNull LiteralArgumentBuilder<CommandSourceStack> tree(
            @NotNull RecordHost plugin,
            @NotNull LiteralArgumentBuilder<CommandSourceStack> wanted) {
        return wanted
                .requires(CommandGates.anyOf(WANTED))
                .executes(context -> executeList(plugin, context))
                .then(Commands.literal("create")
                        // A name, not an online player: the resolver behind it accepts UUIDs and
                        // accounts that have never joined this server, so an officer can file on
                        // someone offline.
                        .then(Commands.argument(TARGET, StringArgumentType.word())
                                .suggests(CommandPlayers.onlineNamesFor(HomelandSecurityPermission.WANTED_CREATE))
                                .executes(context -> executeCreate(plugin, context))));
    }

    private static int executeList(@NotNull RecordHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> asViewer = viewer(plugin, context);
        if (asViewer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player viewer = asViewer.get();

        if (!WantedBoardMenu.PERMISSION.has(viewer)) {
            Messages.send(viewer, MessageKeys.WANTED_LIST_NO_PERMISSION);
            return Command.SINGLE_SUCCESS;
        }

        WantedBoardMenu.open(viewer, plugin, MenuNavigator.Placement.ROOT);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeCreate(@NotNull RecordHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> asOfficer = viewer(plugin, context);
        if (asOfficer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player officer = asOfficer.get();

        if (!HomelandSecurityPermission.WANTED_CREATE.has(officer)) {
            Messages.send(officer, MessageKeys.WANTED_CREATE_NO_PERMISSION);
            return Command.SINGLE_SUCCESS;
        }

        String targetInput = CommandArguments.string(context, TARGET);
        CommandPlayers.withTarget(plugin, officer, targetInput,
                target -> WantedCreateMenu.open(officer, plugin, target.uniqueIdentifier(), target.name(),
                        MenuNavigator.Placement.ROOT));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * The player behind the command, or empty once the reason they cannot have one has been sent.
     * Both branches end in a dialog, and the record store both read from may still be loading.
     */
    private static @NotNull Optional<Player> viewer(@NotNull RecordHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.WANTED_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Optional.empty();
        }
        if (!plugin.isPlayerRecordManagerReady()) {
            Messages.send(sender, MessageKeys.WANTED_RECORDS_LOADING);
            return Optional.empty();
        }
        return asPlayer;
    }
}
