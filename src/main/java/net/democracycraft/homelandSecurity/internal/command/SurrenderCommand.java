package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.SurrenderConfirmMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.SurrenderService;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;

/**
 * {@code /hs surrender} - opens the dialog to turn yourself in, for a wanted player standing in a
 * police processing room.
 * <p>
 * No target argument, and there never will be one: surrendering is something only you can do for
 * yourself. Handing somebody else in is an arrest, and that already has a flow.
 * <p>
 * The command is a convenience, not a second way in. Walking into the room offers the dialog
 * already; this is for the player who dismissed it, or who wants it back without stepping outside
 * and in again. It refuses from anywhere else, which is the whole design: a surrender is a journey
 * to the police station, not a keystroke that erases a manhunt from wherever you are hiding.
 */
public record SurrenderCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    public SurrenderCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("surrender")
                .commandDescription(Description.of("Turns yourself in at the processing room you are standing in"))
                .permission(SurrenderConfirmMenu.PERMISSION.getPermission())
                .handler(this::execute)
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.SURRENDER_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player player = asPlayer.get();

        if (!plugin.isInvestigationManagerReady()) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return;
        }

        SurrenderService surrenderService = plugin.findSurrenderService().orElse(null);
        if (surrenderService == null) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return;
        }

        // Spoken, unlike the walk-in: somebody who typed this asked a question and is owed an answer.
        surrenderService.processingRoomAt(player).ifPresentOrElse(
                processingRoom -> SurrenderConfirmMenu.open(plugin, player, processingRoom, false),
                () -> Messages.send(player, MessageKeys.SURRENDER_NOT_IN_PROCESSING_ROOM));
    }
}
