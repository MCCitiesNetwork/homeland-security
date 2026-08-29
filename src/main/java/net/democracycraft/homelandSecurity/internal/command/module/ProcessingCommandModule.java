package net.democracycraft.homelandSecurity.internal.command.module;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.ProcessingRoomListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.ProcessingRoomListMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The processing-room guide.
 * <p>
 * Usage:
 * <ul>
 *   <li>{@code /hs processing} - pick a processing room from the list (nearest first) and start
 *       the compass action bar towards it</li>
 *   <li>{@code /hs processing gps off} - switch the guide off</li>
 * </ul>
 */
public class ProcessingCommandModule implements CommandModule {

    private final @NotNull HomelandSecurity plugin;

    public ProcessingCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "processing";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Guides you to a processing room");
    }

    @Override
    public int getMinArgs() {
        return 0;
    }

    @Override
    public @NotNull List<String> getPermissions() {
        return List.of(HomelandSecurityPermission.JAIL_PROCESSING_GPS.getPermission());
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        return switch (args.length) {
            case 1 -> "gps".startsWith(args[0].toLowerCase(Locale.ROOT)) ? List.of("gps") : List.of();
            case 2 -> args[0].equalsIgnoreCase("gps") && "off".startsWith(args[1].toLowerCase(Locale.ROOT))
                    ? List.of("off") : List.of();
            default -> List.of();
        };
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!(sender instanceof Player officer)) {
            sender.sendMessage(Component.text("Only players can be guided: the guide is an action bar.", NamedTextColor.RED));
            return false;
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase("gps") && args[1].equalsIgnoreCase("off")) {
            boolean wasGuiding = plugin.getProcessingGuideManager().stopGuide(officer.getUniqueId());
            officer.sendMessage(Component.text(
                    wasGuiding ? "Processing guide switched off." : "No processing guide was running.",
                    NamedTextColor.YELLOW));
            return true;
        }

        List<Region> rooms = new ArrayList<>(plugin.getPoliceRegionManager().getPoliceRegions(PoliceFlagType.PROCESSING_ROOM));
        if (rooms.isEmpty()) {
            officer.sendMessage(Component.text("There are no processing rooms configured.", NamedTextColor.RED));
            return false;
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
        return true;
    }
}
