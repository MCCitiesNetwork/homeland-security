package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.CaseBoardMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The hub a detective opens to decide what to work on.
 * <p>
 * There used to be two screens split by claim state: {@code /cases} listed the emergency reports
 * nobody had taken, {@code /hs investigation} listed the cases you were already on. That is not a
 * question a detective asks - "what should I pick up?" needed both screens, and neither showed what
 * the rest of the force was doing. A report was never a separate thing either: an
 * {@link EmergencyReportDto} carries an investigation id, so an unclaimed report is a case nobody
 * has taken.
 * <p>
 * One button per {@link CaseSection}, each opening that section's own screen. A section the viewer
 * may not see, or that has nothing in it, gets no button - a button leading to an empty screen is
 * worse than no button at all.
 */
@Dialog
public class CaseBoardMenu extends HomelandSecurityMenu<CaseBoardMenuConfig> implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull CaseBoardContents contents;

    private CaseBoardMenu(
            @NotNull CaseBoardMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CaseBoardContents contents) {
        super(config);
        this.plugin = plugin;
        this.viewer = viewer;
        this.contents = contents;
    }

    /**
     * Gathers everything the viewer may see, then draws the hub around it.
     * <p>
     * The outstanding reports are fetched first for the same reason the reports screen now does it:
     * a menu built before its data arrives renders empty and stays that way.
     */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin) {
        CaseBoardContents.gather(viewer, plugin).thenAccept(contents ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline()) {
                        return;
                    }
                    MenuNavigator.openRoot(viewer,
                            new CaseBoardMenu(plugin.getCaseBoardMenuConfig(), plugin, viewer, contents));
                }));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        // Rebuilt from the case list as it stands now, so returning after claiming one does not
        // still count it as unclaimed. The reports themselves are re-read by gather() on the next
        // open(); a claim removes the case from the section either way, since it now has a
        // detective.
        return new CaseBoardMenu(config, plugin, viewer, contents.refreshed(viewer, plugin));
    }

    @net.democracycraft.democracyLib.api.dialog.DialogBody(id = "empty", order = 1)
    public @Nullable DialogBody emptyNotice() {
        return contents.isEmpty() ? DialogBody.plainMessage(config.getNothing()) : null;
    }

    @DialogButton(id = "sections", order = 2)
    public @NotNull List<ActionButton> sectionButtons() {
        List<ActionButton> buttons = new ArrayList<>();

        for (CaseSection section : CaseSection.values()) {
            int count = contents.countFor(section);
            if (count == 0 || !section.visibleTo(viewer)) {
                continue;
            }

            buttons.add(ActionButton.builder(label(section, count))
                    .width(config.getSectionButtonWidth())
                    .action(DialogAction.customClick((_, audience) -> {
                        if (audience instanceof Player player) {
                            CaseSectionMenu.open(player, plugin, section);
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

    private @NotNull Component label(@NotNull CaseSection section, int count) {
        Map<String, String> placeholders = Map.of("%count%", String.valueOf(count));

        return switch (section) {
            case UNCLAIMED -> config.getUnclaimedButton(placeholders);
            case YOURS -> config.getYoursButton(placeholders);
            case OTHERS -> config.getOthersButton(placeholders);
            case CLOSED -> config.getClosedButton(placeholders);
        };
    }
}
