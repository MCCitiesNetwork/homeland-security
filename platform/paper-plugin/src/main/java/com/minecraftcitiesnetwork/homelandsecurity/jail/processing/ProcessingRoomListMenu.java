package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The processing rooms, nearest first. Picking one opens the escort screen for that room.
 * <p>
 * The player being escorted is whoever the officer holds in handcuffs, read when the screen is
 * built. With nobody in handcuffs the screen still guides the officer there alone.
 */
public class ProcessingRoomListMenu extends ListScreen<Region> {

    private final @NotNull JailHost plugin;
    private final @NotNull List<Region> processingRooms;
    private final boolean escorting;
    private final @NotNull ScreenText<ProcessingRoomListMenuSettings> text;

    /** How far each room is from the officer, by room, worked out once for the screen. */
    private final @NotNull Map<String, Double> distances = new HashMap<>();

    private ProcessingRoomListMenu(
            @NotNull JailHost plugin,
            @NotNull Player officer,
            @NotNull List<Region> processingRooms,
            @NotNull ListView view
    ) {
        super(plugin::dialogStyle, officer, view);
        this.plugin = plugin;
        this.processingRooms = processingRooms;
        Optional<String> escortedName = HandCuffsImp.findCuffedBy(officer.getUniqueId()).map(Player::getName);
        this.escorting = escortedName.isPresent();
        this.text = new ScreenText<>(plugin.jailMenuConfigProvider().processingRoomListMenuConfig(),
                escortedName.map(name -> Map.of("%player_name%", name)).orElse(Map.of()));
        for (Region room : processingRooms) {
            distances.put(room.identifier(), distanceTo(room, officer));
        }
    }

    /**
     * Opens the room list for {@code officer} as the start of a new trail.
     */
    public static void open(@NotNull JailHost plugin, @NotNull Player officer, @NotNull List<Region> processingRooms) {
        MenuNavigator.openRoot(officer,
                new ProcessingRoomListMenu(plugin, officer, List.copyOf(processingRooms), ListView.FIRST));
    }

    /**
     * Horizontal distance from the officer to a room's center, the point the guide steers towards.
     * A room in another world, or one whose center cannot be found, counts as farthest.
     */
    private static double distanceTo(@NotNull Region room, @NotNull Player viewer) {
        return ProcessingGuideManagerImp.regionCenter(room, viewer.getWorld())
                .filter(center -> center.getWorld() != null && center.getWorld().equals(viewer.getWorld()))
                .map(center -> Math.hypot(center.getX() - Positions.of(viewer).getX(), center.getZ() - Positions.of(viewer).getZ()))
                .orElse(Double.POSITIVE_INFINITY);
    }

    @Override
    protected @NotNull Collection<Region> items() {
        return processingRooms;
    }

    @Override
    protected @NotNull ListScreen<Region> at(@NotNull ListView view) {
        return new ProcessingRoomListMenu(plugin, viewer, processingRooms, view);
    }

    private double distanceOf(@NotNull Region room) {
        return Objects.requireNonNull(distances.get(room.identifier()), "Every listed room has a distance.");
    }

    /** Nearest first: the list is for choosing where to walk. */
    @Override
    protected @NotNull ListQuery<Region> query(@NotNull ListView view) {
        return new ListQuery<>("", List.of(),
                Comparator.comparingDouble(room -> distanceOf(room)), view.page());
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
                "%room_name%", room.identifier(),
                "%distance%", settings.distance(distanceOf(room))));
        return ListRow.button(label, (player, _) ->
                MenuNavigator.open(player, new ProcessingRoomConfirmMenu(plugin, player, room)));
    }
}
