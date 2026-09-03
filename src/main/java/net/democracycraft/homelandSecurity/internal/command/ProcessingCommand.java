package net.democracycraft.homelandSecurity.internal.command;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.ProcessingRoomListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.ProcessingRoomListMenu;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The processing-room guide.
 * <ul>
 *   <li>{@code /hs processing} - pick a processing room from the list (nearest first) and start
 *       the compass action bar towards it</li>
 *   <li>{@code /hs processing gps cancel} - call the guide off ({@code off} still works)</li>
 * </ul>
 */
public record ProcessingCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    public ProcessingCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command.Builder<Source> processing = builder
                .literal("processing")
                .permission(HomelandSecurityPermission.JAIL_PROCESSING_GPS.getPermission());

        return List.of(
                processing
                        .commandDescription(Description.of("Guides you to a processing room"))
                        .handler(this::openRoomList)
                        .build(),
                processing
                        .literal("gps")
                        .literal("cancel", "off")
                        .commandDescription(Description.of("Cancels the processing room guide"))
                        .handler(this::cancelGuide)
                        .build()
        );
    }

    private void cancelGuide(@NotNull CommandContext<Source> context) {
        Player officer = officer(context);
        if (officer == null) {
            return;
        }

        boolean wasGuiding = plugin.getProcessingGuideManager().stopGuide(officer.getUniqueId());
        Messages.send(officer, wasGuiding ? MessageKeys.PROCESSING_GUIDE_OFF : MessageKeys.PROCESSING_GUIDE_NOT_RUNNING);
    }

    private void openRoomList(@NotNull CommandContext<Source> context) {
        Player officer = officer(context);
        if (officer == null) {
            return;
        }

        List<Region> rooms = new ArrayList<>(plugin.getPoliceRegionManager().getPoliceRegions(PoliceFlagType.PROCESSING_ROOM));
        if (rooms.isEmpty()) {
            Messages.send(officer, MessageKeys.PROCESSING_NO_ROOMS);
            return;
        }

        ProcessingRoomListMenu menu = new ProcessingRoomListMenu(
                plugin,
                officer,
                rooms,
                new ProcessingRoomListMenuConfig(plugin.getJailMenuConfigProvider().getProcessingRoomListMenuConfig())
        );

        Dialog dialog = DialogFactory.create(menu);
        if (dialog != null) {
            officer.showDialog(dialog);
        }
    }

    /**
     * The guide is a compass on the officer's own screen, so there is nobody to guide when the
     * console runs it.
     */
    private @Nullable Player officer(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (sender instanceof Player officer) {
            return officer;
        }
        Messages.send(sender, MessageKeys.PROCESSING_PLAYERS_ONLY);
        return null;
    }
}
