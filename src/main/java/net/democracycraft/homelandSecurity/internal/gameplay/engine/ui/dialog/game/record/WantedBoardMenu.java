package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Who is wanted, split by whether anyone can do anything about them.
 * <p>
 * It was one list of everyone carrying a wanted level, which answers the wrong question: an officer
 * reading it usually wants to know who is reachable right now, and those names were scattered
 * through the rest. It also had no way out - no back button and no close - so the only exit was the
 * escape key.
 */
@Dialog
public class WantedBoardMenu extends HomelandSecurityMenu<WantedListMenuConfig> implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull List<CriminalRecord> wanted;

    private WantedBoardMenu(
            @NotNull WantedListMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull List<CriminalRecord> wanted) {
        super(config);
        this.plugin = plugin;
        this.wanted = wanted;
    }

    /** Loads who is wanted, then draws the hub around the counts. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin) {
        plugin.getPlayerRecordManager().findWantedCriminalRecords()
                .thenAccept(wanted -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline()) {
                        return;
                    }
                    WantedListMenuConfig config = new WantedListMenuConfig(
                            plugin.getWantedListMenuConfig(),
                            Map.of("%wanted_count%", String.valueOf(wanted.size())));

                    MenuNavigator.openRoot(viewer, new WantedBoardMenu(config, plugin, new ArrayList<>(wanted)));
                }))
                .exceptionally(failed -> {
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            Messages.send(viewer, MessageKeys.WANTED_LOAD_FAILED));
                    return null;
                });
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new WantedBoardMenu(config, plugin, wanted);
    }

    @net.democracycraft.democracyLib.api.dialog.DialogBody(id = "empty", order = 1)
    public @Nullable DialogBody emptyNotice() {
        return wanted.isEmpty() ? DialogBody.plainMessage(config.getNothing()) : null;
    }

    @DialogButton(id = "groups", order = 2)
    public @NotNull List<ActionButton> groupButtons() {
        List<ActionButton> buttons = new ArrayList<>();

        for (WantedGroup group : WantedGroup.values()) {
            int count = (int) wanted.stream().filter(record -> group.contains(plugin, record)).count();
            // A group with nobody in it leads to an empty screen, so it gets no button. All is the
            // exception: with nobody wanted at all the hub says so in its body instead.
            if (count == 0) {
                continue;
            }

            buttons.add(ActionButton.builder(label(group, count))
                    .width(config.getGroupButtonWidth())
                    .action(DialogAction.customClick((_, audience) -> {
                        if (audience instanceof Player player) {
                            WantedListMenu.open(player, plugin, group, 0);
                        }
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }
        return buttons;
    }

    @DialogButton(id = "close", order = 10)
    public @NotNull ActionButton.Builder closeButton() {
        return ActionButton.builder(config.getCloseButton()).width(config.getCloseButtonWidth());
    }

    @DialogButtonHandler(buttonId = "close")
    public void handleClose(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        MenuNavigator.back(player);
    }

    private @NotNull Component label(@NotNull WantedGroup group, int count) {
        Map<String, String> placeholders = Map.of("%count%", String.valueOf(count));

        return switch (group) {
            case ONLINE -> config.getOnlineButton(placeholders);
            case OFFLINE -> config.getOfflineButton(placeholders);
            case ALL -> config.getAllButton(placeholders);
        };
    }
}
