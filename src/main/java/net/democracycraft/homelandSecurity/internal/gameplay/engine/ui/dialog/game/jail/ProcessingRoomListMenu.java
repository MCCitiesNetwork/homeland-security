package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.ProcessingRoomListMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.ProcessingGuideManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The processing rooms, nearest first. Picking one opens the escort screen for that room.
 * <p>
 * The player being escorted is whoever the officer holds in handcuffs, read when the screen is
 * built. With nobody in handcuffs the screen still guides the officer there alone.
 */
public class ProcessingRoomListMenu extends ListScreen<Region> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull List<Region> processingRooms;
    private final boolean escorting;
    private final @NotNull ScreenText<ProcessingRoomListMenuSettings> text;

    /** How far each room is from the officer, by room, worked out once for the screen. */
    private final @NotNull Map<String, Double> distances = new HashMap<>();

    private ProcessingRoomListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player officer,
            @NotNull List<Region> processingRooms,
            @NotNull ListView view
    ) {
        super(plugin::getDialogStyle, officer, view);
        this.plugin = plugin;
        this.processingRooms = processingRooms;
        String escortedName = HandCuffsImp.findCuffedBy(officer.getUniqueId()).map(Player::getName).orElse(null);
        this.escorting = escortedName != null;
        this.text = new ScreenText<>(plugin.getJailMenuConfigProvider().getProcessingRoomListMenuConfig(),
                escortedName == null ? Map.of() : Map.of("%player_name%", escortedName));
        for (Region room : processingRooms) {
            distances.put(room.getIdentifier(), distanceTo(room, officer));
        }
    }

    /**
     * Opens the room list for {@code officer} as the start of a new trail.
     */
    public static void open(@NotNull HomelandSecurity plugin, @NotNull Player officer, @NotNull List<Region> processingRooms) {
        MenuNavigator.openRoot(officer,
                new ProcessingRoomListMenu(plugin, officer, List.copyOf(processingRooms), ListView.FIRST));
    }

    /**
     * Horizontal distance from the officer to a room's center, the point the guide steers towards.
     * A room in another world, or one whose center cannot be found, counts as farthest.
     */
    private static double distanceTo(@NotNull Region room, @NotNull Player viewer) {
        var center = ProcessingGuideManagerImp.regionCenter(room, viewer.getWorld());
        if (center == null || center.getWorld() == null || !center.getWorld().equals(viewer.getWorld())) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.hypot(center.getX() - viewer.getLocation().getX(), center.getZ() - viewer.getLocation().getZ());
    }

    @Override
    protected @NotNull Collection<Region> items() {
        return processingRooms;
    }

    @Override
    protected @NotNull ListScreen<Region> at(@NotNull ListView view) {
        return new ProcessingRoomListMenu(plugin, viewer, processingRooms, view);
    }

    /** Nearest first: the list is for choosing where to walk. */
    @Override
    protected @NotNull ListQuery<Region> query(@NotNull ListView view) {
        return new ListQuery<>("", List.of(),
                Comparator.comparingDouble(room -> distances.get(room.getIdentifier())), view.page());
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component area() {
        ProcessingRoomListMenuSettings settings = text.settings();
        return text.text(escorting ? settings.titleArea() : settings.titleAreaAlone());
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noRoomsMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull Region room) {
        ProcessingRoomListMenuSettings settings = text.settings();
        Component label = text.text(settings.roomRowLabel(), Map.of(
                "%room_name%", room.getIdentifier(),
                "%distance%", settings.distance(distances.get(room.getIdentifier()))));
        return ListRow.button(label, (player, _) ->
                MenuNavigator.open(player, new ProcessingRoomConfirmMenu(plugin, player, room)));
    }
}
