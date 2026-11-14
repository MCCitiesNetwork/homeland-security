package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.StyleColour;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.home.HomeMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin.AdminToolsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit.VoidedListMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.duel.DuelChallengeMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.emergency.EmergencyCallsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.DebtPlaceholders;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.MyDebtsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.MyStatusMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.OutstandingDebtsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerLookupMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedBoardMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.settings.SettingsMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Home, the screen a bare {@code /hs} opens: the viewer's wanted level and unpaid fines, and one
 * button for each screen they may use. Each button opens its screen on top of Home.
 */
public class HomeMenu implements NavigableMenu {

    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<HomeMenuSettings> text;

    private HomeMenu(@NotNull CriminalRecord criminalRecord, @NotNull HomelandSecurity plugin, @NotNull Player viewer) {
        this.criminalRecord = criminalRecord;
        this.plugin = plugin;
        this.viewer = viewer;
        long owed = DebtPlaceholders.owedBy(plugin, viewer.getUniqueId());
        this.text = new ScreenText<>(plugin.getHomeMenuConfig(), Map.of(
                "%player_name%", viewer.getName(),
                "%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()),
                "%debt%", Cents.format(plugin.getPayoutService(), owed)));
    }

    /** Loads the viewer's record, then opens Home as the start of a fresh trail, as {@code /hs} does. Main thread. */
    public static void openRoot(@NotNull Player viewer, @NotNull HomelandSecurity plugin) {
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ROOT,
                plugin.getPlayerRecordManager().getOrCreateCriminalRecord(viewer.getUniqueId()),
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
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, text.text(text.settings().summaryMiniMessage()))),
                List.of(),
                HomeEntry.allowed(viewer::hasPermission).stream()
                        .map(entry -> MenuDialogs.button(current, ButtonRole.OPEN, label(entry, current), tooltip(entry),
                                (player, _) -> open(player, entry)))
                        .toList(),
                MenuDialogs.backExit(current, viewer));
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
    private @Nullable Component tooltip(@NotNull HomeEntry entry) {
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
        return template.isBlank() ? null : text.text(template);
    }

    private @NotNull Component counted(@NotNull String template, int count) {
        return text.text(template, Map.of("%count%", String.valueOf(count)));
    }

    /** The reports are an in-memory map and their future is already complete, so this never waits. */
    private int unansweredCalls() {
        return plugin.findInvestigationManager()
                .map(cases -> EmergencyCallsMenu.unansweredCount(cases,
                        plugin.getEmergencyManager().getAllReports().getNow(List.of())))
                .orElse(0);
    }

    /** Online players who are wanted. Their records are loaded when they join. */
    private int onlineWanted() {
        int count = 0;
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            if (plugin.getPlayerRecordManager().getCachedCriminalRecord(online.getUniqueId())
                    .filter(record -> record.getWantedLevel() > 0).isPresent()) {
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
            case MY_DEBTS -> MyDebtsMenu.open(player, plugin, onTop);
            case CASE_BOARD -> CaseBoardMenu.open(player, plugin, onTop);
            case EMERGENCY_CALLS -> EmergencyCallsMenu.open(player, plugin, onTop);
            case MOST_WANTED -> WantedBoardMenu.open(player, plugin, onTop);
            case LOOK_UP -> PlayerLookupMenu.open(player, plugin);
            case OUTSTANDING_DEBTS -> OutstandingDebtsMenu.open(player, plugin, onTop);
            case VOIDED -> VoidedListMenu.open(player, plugin, onTop);
            case DUEL -> DuelChallengeMenu.open(player, plugin, onTop);
            case SETTINGS -> SettingsMenu.open(player, plugin, onTop);
            case ADMIN -> AdminToolsMenu.open(player, plugin, onTop);
        }
    }
}
