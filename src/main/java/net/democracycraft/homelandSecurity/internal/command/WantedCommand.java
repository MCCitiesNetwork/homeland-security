package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedCreateMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedBoardMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.permission.Permission;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The wanted list and the entries behind it.
 * <ul>
 *   <li>{@code /hs wanted} - everyone currently wanted, highest level first</li>
 *   <li>{@code /hs wanted create <player>} - file a wanted entry by hand</li>
 * </ul>
 */
public record WantedCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    private static final String TARGET = "player";

    /**
     * The any-of gate the old module declared. Viewing and creating are checked separately against
     * their own nodes, because each denial has its own message to explain itself with.
     */
    private static final Permission WANTED = CommandPlayers.anyOf(WantedBoardMenu.PERMISSION,
            HomelandSecurityPermission.WANTED_CREATE);

    public WantedCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        return build(builder.literal("wanted"));
    }

    /**
     * {@code /wanted} and {@code /wanted create <player>}, the standalone forms.
     * <p>
     * A root of its own rather than an alias, so it needs the manager the tree is registered with
     * rather than the {@code /hs} builder every other bean receives. Both are built by the same
     * method as the subcommands: a shortcut that reimplements what it points at drifts from it.
     *
     * @param manager the manager these commands will be registered with
     */
    public @NotNull List<Command<? extends Source>> shortcutCommands(@NotNull CommandManager<Source> manager) {
        return build(manager.commandBuilder("wanted"));
    }

    private @NotNull List<Command<? extends Source>> build(@NotNull Command.Builder<Source> wanted) {
        return List.of(
                wanted.commandDescription(Description.of("Shows everyone currently wanted"))
                        .permission(WANTED)
                        .handler(this::executeList)
                        .build(),
                wanted.literal("create")
                        // A name, not an online player: the resolver behind it accepts UUIDs and
                        // accounts that have never joined this server, so an officer can file on
                        // someone offline.
                        .required(TARGET, StringParser.stringParser(), CommandPlayers.onlineNamesFor(HomelandSecurityPermission.WANTED_CREATE))
                        .commandDescription(Description.of("Files a wanted entry against a player"))
                        .permission(WANTED)
                        .handler(this::executeCreate)
                        .build()
        );
    }

    private void executeList(@NotNull CommandContext<Source> context) {
        Player viewer = viewer(context);
        if (viewer == null) {
            return;
        }

        if (!WantedBoardMenu.PERMISSION.has(viewer)) {
            Messages.send(viewer, MessageKeys.WANTED_LIST_NO_PERMISSION);
            return;
        }

        WantedBoardMenu.open(viewer, plugin, MenuNavigator.Placement.ROOT);
    }

    private void executeCreate(@NotNull CommandContext<Source> context) {
        Player officer = viewer(context);
        if (officer == null) {
            return;
        }

        if (!HomelandSecurityPermission.WANTED_CREATE.has(officer)) {
            Messages.send(officer, MessageKeys.WANTED_CREATE_NO_PERMISSION);
            return;
        }

        String targetInput = context.get(TARGET);
        CommandPlayers.withTarget(plugin, officer, targetInput,
                target -> WantedCreateMenu.open(officer, plugin, target.uniqueIdentifier(), target.name(),
                        MenuNavigator.Placement.ROOT));
    }

    /**
     * The player behind the command, or null once the reason they cannot have one has been sent.
     * Both branches end in a dialog, and the record store both read from may still be loading.
     */
    private @Nullable Player viewer(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.WANTED_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return null;
        }
        Player player = asPlayer.get();
        if (!plugin.isPlayerRecordManagerReady()) {
            Messages.send(sender, MessageKeys.WANTED_RECORDS_LOADING);
            return null;
        }
        return player;
    }
}
