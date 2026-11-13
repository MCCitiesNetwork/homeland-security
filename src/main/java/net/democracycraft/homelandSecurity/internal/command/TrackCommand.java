package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code /hs track cancel} - calls off the wanted-player tracking compass.
 * <p>
 * Tracking starts from the wanted list; this command exists so an officer can call off a hunt
 * without reopening the screen that started it.
 * <p>
 * Cancel, not off: a track is a thing an officer began and can abandon, not a setting that stays
 * how it was left. {@code off} is kept as an alias so the old spelling still works.
 */
public record TrackCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    public TrackCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        return List.of(
                builder
                        .literal("track")
                        .literal("cancel", "off")
                        .permission(HomelandSecurityPermission.OFFICER.getPermission())
                        .commandDescription(Description.of("Cancels the track you were following"))
                        .handler(this::cancelTracking)
                        .build()
        );
    }

    private void cancelTracking(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        // Same reason as the processing guide: the compass is an action bar on a screen.
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.PROCESSING_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player officer = asPlayer.get();

        boolean wasTracking = plugin.getPlayerTrackingManager().stopTracking(officer.getUniqueId());
        Messages.send(officer, wasTracking ? MessageKeys.TRACKING_STOPPED : MessageKeys.TRACKING_NOT_RUNNING);
    }
}
