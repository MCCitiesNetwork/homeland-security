package com.minecraftcitiesnetwork.homelandsecurity.home;

import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.admin.AdminToolsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.StyleColour;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ClickHandler;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelChallengeMenu;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyCallsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.fine.MyDebtsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.OutstandingDebtsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordPlaceholders;
import com.minecraftcitiesnetwork.homelandsecurity.record.MyStatusMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.board.WantedBoardMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerLookupMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidedListMenu;
import com.minecraftcitiesnetwork.homelandsecurity.settings.SettingsMenu;
import io.papermc.paper.dialog.Dialog;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Home, the screen a bare {@code /hs} opens: the viewer's wanted level and unpaid fines, and one
 * button for each screen they may use. Each button opens its screen on top of Home.
 */
public class HomeMenu implements NavigableMenu {

    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull HomeHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<HomeMenuSettings> text;

    private HomeMenu(@NotNull CriminalRecord criminalRecord, @NotNull HomeHost plugin, @NotNull Player viewer) {
        this.criminalRecord = criminalRecord;
        this.plugin = plugin;
        this.viewer = viewer;
        long owed = CriminalRecordPlaceholders.owedBy(plugin, viewer.getUniqueId());
        this.text = new ScreenText<>(plugin.homeMenuConfig(), Map.of(
                "%player_name%", viewer.getName(),
                "%wanted_level%", String.valueOf(criminalRecord.wantedLevel()),
                "%debt%", Cents.format(plugin.payoutService(), owed)));
    }

    /** Loads the viewer's record, then opens Home as the start of a fresh trail, as {@code /hs} does. Main thread. */
    public static void openRoot(@NotNull Player viewer, @NotNull HomeHost plugin) {
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ROOT,
                plugin.playerRecordManager().getOrCreateCriminalRecord(viewer.getUniqueId()),
                record -> Opening.screen(new HomeMenu(record, plugin, viewer)));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new HomeMenu(criminalRecord, plugin, viewer);
    }

    @Override
    public @NotNull Component subject() {
        return text.text(text.settings().backSubject());
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, text.text(text.settings().summaryLine()))),
                List.of(),
                HomeEntry.allowed(viewer::hasPermission).stream()
                        .map(entry -> button(entry, current))
                        .toList(),
                MenuDialogs.backExit(current, viewer));
    }

    private @NotNull MenuButton button(@NotNull HomeEntry entry, @NotNull DialogStyle current) {
        ClickHandler handler = (player, _) -> open(player, entry);
        Component label = label(entry, current);
        return tooltip(entry)
                .map(tooltip -> MenuDialogs.button(current, ButtonRole.OPEN, label, tooltip, handler))
                .orElseGet(() -> MenuDialogs.button(current, ButtonRole.OPEN, label, handler));
    }

    private @NotNull Component label(@NotNull HomeEntry entry, @NotNull DialogStyle current) {
        HomeMenuSettings settings = text.settings();
        return switch (entry) {
            case MY_STATUS -> text.text(settings.myStatusLabel());
            case MY_DEBTS -> text.text(settings.myDebtsLabel());
            case CASE_BOARD -> waiting(settings.caseBoardButtonLabel(), settings.caseBoardWaitingText(),
                    unansweredCalls(), current);
            case EMERGENCY_CALLS -> text.text(settings.emergencyCallsButtonLabel());
            case MOST_WANTED -> counted(settings.mostWantedLabel(), onlineWanted());
            case LOOK_UP -> text.text(settings.lookUpLabel());
            case OUTSTANDING_DEBTS -> counted(settings.outstandingDebtsLabel(),
                    plugin.findFineDebts().map(FineDebts::outstandingDebtCount).orElse(0));
            case VOIDED -> waiting(settings.voidedButtonLabel(), settings.voidedWaitingText(),
                    plugin.findRecordVoider().map(voider -> voider.toReviewCount()).orElse(0), current);
            case DUEL -> text.text(settings.duelLabel());
            case SETTINGS -> text.text(settings.settingsLabel());
            case ADMIN -> text.text(settings.adminLabel());
        };
    }

    /**
     * {@code label}, followed while {@code count} is above zero by {@code waitingText} in the style's
     * waiting colour, bold: what waits on the player is what their eye should land on.
     */
    private @NotNull Component waiting(@NotNull String label, @NotNull String waitingText, int count,
                                       @NotNull DialogStyle current) {
        Component name = text.text(label);
        if (count <= 0 || waitingText.isBlank()) {
            return name;
        }
        return name.append(Component.space()).append(text.text(waitingText, Map.of("%count%", String.valueOf(count)))
                .color(current.colour(StyleColour.WAITING)).decorate(TextDecoration.BOLD));
    }

    /** The button's hover description, or none when its template is blank. */
    private @NotNull Optional<Component> tooltip(@NotNull HomeEntry entry) {
        HomeMenuSettings settings = text.settings();
        String template = switch (entry) {
            case MY_STATUS -> settings.myStatusTooltip();
            case MY_DEBTS -> settings.myDebtsTooltip();
            case CASE_BOARD -> settings.caseBoardTooltip();
            case EMERGENCY_CALLS -> settings.emergencyCallsTooltip();
            case MOST_WANTED -> settings.mostWantedTooltip();
            case LOOK_UP -> settings.lookUpTooltip();
            case OUTSTANDING_DEBTS -> settings.outstandingDebtsTooltip();
            case VOIDED -> settings.voidedTooltip();
            case DUEL -> settings.duelTooltip();
            case SETTINGS -> settings.settingsTooltip();
            case ADMIN -> settings.adminTooltip();
        };
        return template.isBlank() ? Optional.empty() : Optional.of(text.text(template));
    }

    private @NotNull Component counted(@NotNull String template, int count) {
        return text.text(template, Map.of("%count%", String.valueOf(count)));
    }

    /** The reports are an in-memory map and their future is already complete, so this never waits. */
    private int unansweredCalls() {
        return plugin.findInvestigationManager()
                .map(cases -> EmergencyCallsMenu.unansweredCount(cases,
                        plugin.emergencyManager().allReports().getNow(List.of())))
                .orElse(0);
    }

    /** Players online to the viewer who are wanted. Their records are loaded when they join. */
    private int onlineWanted() {
        int count = 0;
        Visibility visibility = Visibility.of(plugin.plugin().getServer());
        for (Player online : plugin.plugin().getServer().getOnlinePlayers()) {
            if (visibility.canSee(viewer, online) && plugin.playerRecordManager().getCachedCriminalRecord(online.getUniqueId())
                    .filter(record -> record.wantedLevel() > 0).isPresent()) {
                count++;
            }
        }
        return count;
    }

    /**
     * The click arrives from the client: the node can have gone, and the dialog closes as the
     * engine's gate does. Each screen opens itself and says for itself when it is not ready.
     */
    private void open(@NotNull Player player, @NotNull HomeEntry entry) {
        if (!entry.allows(player::hasPermission)) {
            player.closeDialog();
            return;
        }
        MenuNavigator.Placement onTop = MenuNavigator.Placement.ON_TOP;
        switch (entry) {
            case MY_STATUS -> MyStatusMenu.open(player, plugin, criminalRecord, onTop);
            case MY_DEBTS -> MyDebtsMenu.open(player, plugin.fineHost(), onTop);
            case CASE_BOARD -> CaseBoardMenu.open(player, plugin, onTop);
            case EMERGENCY_CALLS -> EmergencyCallsMenu.open(player, plugin, onTop);
            case MOST_WANTED -> WantedBoardMenu.open(player, plugin, onTop);
            case LOOK_UP -> PlayerLookupMenu.open(player, plugin);
            case OUTSTANDING_DEBTS -> OutstandingDebtsMenu.open(player, plugin.fineHost(), onTop);
            case VOIDED -> VoidedListMenu.open(player, plugin, onTop);
            case DUEL -> DuelChallengeMenu.open(player, plugin, onTop);
            case SETTINGS -> SettingsMenu.open(player, plugin, onTop);
            case ADMIN -> AdminToolsMenu.open(player, plugin, onTop);
        }
    }
}
