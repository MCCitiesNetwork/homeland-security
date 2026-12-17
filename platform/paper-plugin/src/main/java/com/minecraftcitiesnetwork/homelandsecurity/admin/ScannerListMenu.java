package com.minecraftcitiesnetwork.homelandsecurity.admin;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scanners, opened from Admin Tools: every investigation scanner location. A row opens the
 * confirmation that removes that scanner, and Add Here adds one at the block the viewer is looking
 * at, as {@code /hs admin scanner add} does.
 */
public class ScannerListMenu extends ListScreen<Location> {

    /** By world, then by position. */
    private static final @NotNull Comparator<Location> ORDER = Comparator
            .comparing((Location location) -> worldName(location))
            .thenComparingInt(Location::getBlockX)
            .thenComparingInt(Location::getBlockY)
            .thenComparingInt(Location::getBlockZ);

    private final @NotNull AdminHost plugin;
    private final @NotNull ScreenText<ScannerListMenuSettings> text;

    private ScannerListMenu(@NotNull AdminHost plugin, @NotNull Player viewer, @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.text = new ScreenText<>(plugin.scannerListMenuConfig(),
                Map.of("%range%", String.valueOf(ScannerAdminCommand.TARGET_BLOCK_RANGE)));
    }

    /** Opens Scanners on top of Admin Tools, on the first page. */
    static void open(@NotNull Player viewer, @NotNull AdminHost plugin) {
        MenuNavigator.open(viewer, new ScannerListMenu(plugin, viewer, ListView.FIRST));
    }

    /** Whether the viewer holds every permission {@code /hs admin scanner} checks. */
    static boolean mayManage(@NotNull Player player) {
        return AdminTool.SCANNERS.permitted(player::hasPermission);
    }

    /** The world, x, y and z of a scanner, which the scanner screens' text takes. */
    static @NotNull Map<String, String> placeholders(@NotNull Location location) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%world%", worldName(location));
        placeholders.put("%x%", String.valueOf(location.getBlockX()));
        placeholders.put("%y%", String.valueOf(location.getBlockY()));
        placeholders.put("%z%", String.valueOf(location.getBlockZ()));
        return placeholders;
    }

    private static @NotNull String worldName(@NotNull Location location) {
        World world = location.getWorld();
        return world == null ? "?" : world.getName();
    }

    @Override
    protected @NotNull Collection<Location> items() {
        return plugin.investigationScannerLocations().locations();
    }

    @Override
    protected @NotNull ListScreen<Location> at(@NotNull ListView view) {
        return new ScannerListMenu(plugin, viewer, view);
    }

    @Override
    protected @NotNull ListQuery<Location> query(@NotNull ListView view) {
        return new ListQuery<>("", List.of(), ORDER, view.page());
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends DialogBody> header(@NotNull DialogStyle style) {
        return List.of(
                MenuDialogs.text(style, text.text(text.settings().countMiniMessage(),
                        Map.of("%count%", String.valueOf(shown().total())))),
                MenuDialogs.text(style, text.text(text.settings().infoLine())));
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().emptyMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull Location location) {
        return ListRow.button(text.text(text.settings().rowEntry(), placeholders(location)),
                (player, _) -> openRemove(player, location));
    }

    @Override
    protected @NotNull List<? extends MenuButton> buttonsBelow(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().addLabel()),
                (player, _) -> addHere(player)));
    }

    /** The click arrives from the client: lost a permission {@code /hs admin scanner} checks, the dialog closes. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return mayManage(player);
    }

    private void openRemove(@NotNull Player player, @NotNull Location location) {
        MenuNavigator.open(player, new RemoveScannerConfirmMenu(plugin, location));
    }

    /**
     * Adds a scanner at the block the viewer is looking at, as {@code /hs admin scanner add} does:
     * refused when they look at nothing in range or at a block that already has one.
     */
    private void addHere(@NotNull Player player) {
        MenuNavigator.act(plugin, player, this, () -> {
            ScannerListMenuSettings settings = text.settings();
            Block aimingBlock = player.getTargetBlockExact(ScannerAdminCommand.TARGET_BLOCK_RANGE);
            if (aimingBlock == null) {
                return Outcome.refused(StatusLine.error(text.text(settings.lookAtBlockResult()))).now();
            }
            Location blockLocation = aimingBlock.getLocation();
            InvestigationScannerLocations scanners = plugin.investigationScannerLocations();
            if (scanners.contains(blockLocation)) {
                return Outcome.refused(StatusLine.error(
                        text.text(settings.alreadyThereStatus(), placeholders(blockLocation)))).now();
            }
            // registerAsync chains insert then cache-add, so the new scanner is on the list once it lands.
            return scanners.registerAsync(blockLocation).thenApply(_ -> Outcome.ok(
                    text.text(settings.addedStatus(), placeholders(blockLocation)), ScannerListMenu.class));
        });
    }
}
