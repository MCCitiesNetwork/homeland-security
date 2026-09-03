package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.ProcessingRoomConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.ProcessingRoomListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.ProcessingGuideManagerImp;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Dialog
public class ProcessingRoomListMenu extends HomelandSecurityMenu<ProcessingRoomListMenuConfig> {

    private final HomelandSecurity plugin;
    private final Player targetPlayer;
    private final List<Region> processingRooms;
    private final int currentPage;
    private final int itemsPerPage;

    public ProcessingRoomListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player targetPlayer,
            @NotNull List<Region> processingRooms,
            @NotNull ProcessingRoomListMenuConfig config,
            int currentPage,
            int itemsPerPage
    ) {
        super(config);
        this.plugin = plugin;
        this.targetPlayer = targetPlayer;
        // Nearest room first: the list exists to pick where to WALK, so distance is the order that
        // matters. Rooms whose center cannot be resolved sink to the bottom instead of vanishing.
        this.processingRooms = processingRooms.stream()
                .sorted(Comparator.comparingDouble(room -> distanceTo(room, targetPlayer)))
                .toList();
        this.currentPage = Math.max(0, currentPage);
        this.itemsPerPage = itemsPerPage;
    }

    /**
     * Horizontal distance from the viewer to a room's center, the same reference point the guide
     * steers towards. Unresolvable or cross-world rooms count as farthest.
     */
    private static double distanceTo(@NotNull Region room, @NotNull Player viewer) {
        var center = ProcessingGuideManagerImp.regionCenter(room, viewer.getWorld());
        if (center == null || center.getWorld() == null || !center.getWorld().equals(viewer.getWorld())) {
            return Double.MAX_VALUE;
        }
        return Math.hypot(center.getX() - viewer.getLocation().getX(), center.getZ() - viewer.getLocation().getZ());
    }

    public ProcessingRoomListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player targetPlayer,
            @NotNull List<Region> processingRooms,
            @NotNull ProcessingRoomListMenuConfig config
    ) {
        this(plugin, targetPlayer, processingRooms, config, 0, 5);
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) processingRooms.size() / itemsPerPage));
    }

    private List<Region> getCurrentPageRooms() {
        int start = currentPage * itemsPerPage;
        int end = Math.min(start + itemsPerPage, processingRooms.size());
        if (start >= processingRooms.size()) {
            return List.of();
        }
        return processingRooms.subList(start, end);
    }

    public Component getTitle() {
        return config.title();
    }

    @DialogBody(id = "page_info", order = 1)
    public io.papermc.paper.registry.data.dialog.body.DialogBody getPageInfoButton() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getPageInfo(Map.of(
                "%current_page%", String.valueOf(currentPage + 1),
                "%total_pages%", String.valueOf(getTotalPages())
        )), config.getPageInfoWidth());
    }

    @DialogButton(id = "room_items", order = 2)
    public List<ActionButton> getRoomButtons() {
        List<Region> pageItems = getCurrentPageRooms();

        if (pageItems.isEmpty()) {
            ActionButton.Builder noRoomsBuilder = ActionButton.builder(config.getNoRooms());
            int w = config.getRoomItemButtonWidth();
            if (w >= 1 && w <= 1024) noRoomsBuilder.width(w);
            return List.of(noRoomsBuilder.build());
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (Region room : pageItems) {
            String roomName = room.getIdentifier();
            double distance = distanceTo(room, targetPlayer);
            String distanceText = distance == Double.MAX_VALUE ? "?" : Math.round(distance) + "m";

            ActionButton.Builder roomBtnBuilder = ActionButton.builder(config.getRoomItemButton(Map.of(
                            "%room_name%", roomName,
                            "%distance%", distanceText)))
                    .action(DialogAction.customClick((response, audience) -> {
                        if (audience instanceof Player officer) {
                            openConfirmMenu(officer, room);
                        }
                    }, ClickCallback.Options.builder().build()));
            int w = config.getRoomItemButtonWidth();
            if (w >= 1 && w <= 1024) roomBtnBuilder.width(w);

            buttons.add(roomBtnBuilder.build());
        }

        return buttons;
    }

    @DialogButton(id = "prev_page", order = 3)
    public ActionButton.Builder getPrevPageButton() {
        if (currentPage <= 0) return null;
        return ActionButton.builder(config.getPreviousPageButton(Map.of()))
                .width(config.getPreviousPageButtonWidth())
                .action(DialogAction.customClick((response, audience) -> {
                    if (audience instanceof Player player) {
                        ProcessingRoomListMenu newMenu = new ProcessingRoomListMenu(plugin, targetPlayer, processingRooms, config, currentPage - 1, itemsPerPage);
                        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(newMenu);
                        if (dialog != null) player.showDialog(dialog);
                    }
                }, ClickCallback.Options.builder().build()));
    }

    @DialogButton(id = "next_page", order = 4)
    public ActionButton.Builder getNextPageButton() {
        if (currentPage >= getTotalPages() - 1) return null;
        return ActionButton.builder(config.getNextPageButton(Map.of()))
                .width(config.getNextPageButtonWidth())
                .action(DialogAction.customClick((response, audience) -> {
                    if (audience instanceof Player player) {
                        ProcessingRoomListMenu newMenu = new ProcessingRoomListMenu(plugin, targetPlayer, processingRooms, config, currentPage + 1, itemsPerPage);
                        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(newMenu);
                        if (dialog != null) player.showDialog(dialog);
                    }
                }, ClickCallback.Options.builder().build()));
    }

    private void openConfirmMenu(@NotNull Player officer, @NotNull Region room) {
        ProcessingRoomConfirmMenuConfig confirmConfig = new ProcessingRoomConfirmMenuConfig(
                plugin.getJailMenuConfigProvider().getProcessingRoomConfirmMenuConfig(),
                Map.of(
                        "%player_name%",
                        targetPlayer.getName(),
                        "%room_name%",
                        room.getIdentifier()
                )
        );

        ProcessingRoomConfirmMenu confirmMenu = new ProcessingRoomConfirmMenu(plugin, targetPlayer, room, confirmConfig);

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(confirmMenu);

        if (dialog != null) {
            officer.showDialog(dialog);
        }
    }

    /**
     * The way out. A screen a player can open must be one they can leave without knowing that
     * escape works, and every list here is something an officer may open to look at and think
     * better of.
     */
    @DialogButton(id = "close", order = 10)
    public @NotNull ActionButton.Builder closeButton() {
        return ActionButton.builder(config.closeButtonText()).width(config.closeButtonWidth());
    }

    @DialogButtonHandler(buttonId = "close")
    public void handleClose(@NotNull DialogContext context) {
        if (context.getAudience() instanceof Player player) {
            player.closeDialog();
        }
    }
}
