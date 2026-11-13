package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;

/**
 * {@code /hs player <name>} - opens a player's file for staff.
 * <p>
 * The name is resolved the way {@code /hs record} resolves a target: online, a UUID, the offline
 * cache, then a lookup for an account never seen here, off the main thread.
 */
public record PlayerFileCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    private static final String TARGET = "player";

    public PlayerFileCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("player")
                // A name, not an online player: the resolver accepts UUIDs and accounts that have never
                // joined this server, which no Bukkit player parser would match.
                .required(TARGET, StringParser.stringParser(),
                        CommandPlayers.onlineNamesFor(PlayerFileMenu.PERMISSION))
                .commandDescription(Description.of("Opens a player's file: their record, cases, debts and the staff actions you may use"))
                .permission(PlayerFileMenu.PERMISSION.getPermission())
                .handler(this::execute)
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(context.sender().source(), MessageKeys.RECORD_FILE_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player viewer = asPlayer.get();
        CommandPlayers.withTarget(plugin, viewer, context.get(TARGET),
                target -> PlayerFileMenu.open(viewer, plugin, target.uniqueIdentifier(), target.name(),
                        MenuNavigator.Placement.ROOT));
    }
}
