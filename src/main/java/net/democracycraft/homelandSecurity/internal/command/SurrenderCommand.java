package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.SurrenderConfirmMenu;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.permission.Permission;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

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
                .permission(Permission.permission(HomelandSecurityPermission.JAIL_SURRENDER.getPermission()))
                .handler(this::execute)
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        Player player = CommandPlayers.playerOrTell(sender, MessageKeys.SURRENDER_PLAYERS_ONLY);
        if (player == null) {
            return;
        }

        if (!plugin.isInvestigationManagerReady()) {
            Messages.send(sender, MessageKeys.COMMON_JAIL_SYSTEM_LOADING);
            return;
        }

        Region processingRoom = processingRoomAt(player);
        if (processingRoom == null) {
            Messages.send(player, MessageKeys.SURRENDER_NOT_IN_PROCESSING_ROOM);
            return;
        }

        // Spoken, unlike the walk-in: somebody who typed this asked a question and is owed an answer.
        SurrenderConfirmMenu.open(plugin, player, processingRoom, false);
    }

    /**
     * The processing room the player is standing in, or null when they are not in one.
     * <p>
     * The region itself, not just the fact of being inside one: the dialog has to know which
     * station is booking them so it can resolve the jail bound to it.
     */
    private @Nullable Region processingRoomAt(@NotNull Player player) {
        var position = player.getLocation();

        // Scoped to their own world: WorldGuard's contains() is coordinates only, so a room in
        // another world sitting at the same numbers would otherwise answer for this one.
        var rooms = plugin.getPoliceRegionManager()
                .getPoliceRegions(PoliceFlagType.PROCESSING_ROOM, position.getWorld());

        for (Region region : rooms) {
            if (region.getWorldGuardRegion()
                    .contains(position.getBlockX(), position.getBlockY(), position.getBlockZ())) {
                return region;
            }
        }
        return null;
    }
}
