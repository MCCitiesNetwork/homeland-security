package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.game.KillLimitConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PlayerFileMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseFind;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailHistoryMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailListMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen.Outcome;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.gameplay.record.KillCounts;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The player file: one screen for staff about one player. It shows the player's record, opens their
 * cases, wanted points, jailings and debts, and offers the staff actions the viewer may use. Each
 * action has its own confirmation or form, and calls what its command calls.
 * <p>
 * Everything the file shows is read again each time it is built, so a result lands on a file that
 * shows it.
 */
public class PlayerFileMenu implements NavigableMenu {

    /** Who may see a player file: this screen, its Cases, Look Up, Home and {@code /hs player}. */
    public static final HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.RECORD_CRIMINAL_OTHER;

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;

    private PlayerFileMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
    }

    /** The player's file, once their record is loaded: what {@link #open} shows, and a landing's stand-in. */
    static @NotNull Pending<CriminalRecord> load(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                                                 @NotNull UUID playerId, @NotNull String playerName) {
        return new Pending<>(plugin.getPlayerRecordManager().getOrCreateCriminalRecord(playerId),
                record -> Opening.screen(new PlayerFileMenu(plugin, viewer, record, playerName)));
    }

    /** Whether {@code menu} is the file of {@code playerId}, for a landing that looks for it on the trail. */
    static boolean isFileOf(@NotNull NavigableMenu menu, @NotNull UUID playerId) {
        return menu instanceof PlayerFileMenu file && file.criminalRecord.getOwnerUniqueIdentifier().equals(playerId);
    }

    /** Loads the player's record, then opens their file where {@code placement} says. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin, @NotNull UUID playerId,
                            @NotNull String playerName, @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, load(viewer, plugin, playerId, playerName));
    }

    /** Opens the file of a record already loaded, where {@code placement} says. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull CriminalRecord criminalRecord, @NotNull String playerName,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement,
                Pending.now(new PlayerFileMenu(plugin, viewer, criminalRecord, playerName)));
    }

    /**
     * Where a staff action from the file lands when what it needs has not loaded yet: on the file,
     * under the style's not-ready line.
     */
    static @NotNull Outcome notReady(@NotNull HomelandSecurity plugin) {
        return Outcome.error(plugin.getDialogStyle().notReadyStatus(), PlayerFileMenu.class);
    }

    /** Whether {@code viewer} may see a player file, and the file's Cases: {@link #PERMISSION}. */
    public static boolean mayOpen(@NotNull Player viewer) {
        return PERMISSION.has(viewer);
    }

    /**
     * Whether {@code viewer} reads {@code owner} through the player file rather than a record: staff
     * get the file for anybody else, since it holds both records' cases. Their own record, and
     * everybody's for a viewer without the file, stays the record.
     */
    public static boolean opensFileOf(@NotNull Player viewer, @NotNull UUID owner) {
        return !viewer.getUniqueId().equals(owner) && mayOpen(viewer);
    }

    /** The file of {@code record}'s owner where {@link #opensFileOf} says, and their criminal record otherwise. */
    static @NotNull NavigableMenu fileOrRecord(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                                               @NotNull CriminalRecord record, @NotNull String playerName) {
        return opensFileOf(viewer, record.getOwnerUniqueIdentifier())
                ? new PlayerFileMenu(plugin, viewer, record, playerName)
                : CriminalRecordMenu.create(viewer, plugin, record, playerName);
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return mayOpen(player);
    }

    /** The time left on the player's sentence, or zero when they have none or the jail has not loaded. */
    static long remainingMs(@NotNull HomelandSecurity plugin, @NotNull UUID playerId) {
        return plugin.findJailingManager().map(jailing -> jailing.getRemainingSentenceMs(playerId).orElse(0L)).orElse(0L);
    }

    /** The title, bound with the name only: the screens under this one read it for their Back button. */
    @Override
    public @NotNull Component subject() {
        return new ScreenText<>(plugin.getPlayerFileMenuConfig(), Map.of("%player_name%", playerName)).title();
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new PlayerFileMenu(plugin, viewer, criminalRecord, playerName);
    }

    /** The file's text, worked out from the record, the jail and the debts as they stand now. */
    private @NotNull ScreenText<PlayerFileMenuSettings> text() {
        List<WantedLevelHistoryEntryDto> outstanding = WantedChargeLedger.outstandingEntries(criminalRecord);
        int outstandingPoints = 0;
        for (WantedLevelHistoryEntryDto entry : outstanding) {
            outstandingPoints += entry.newWantedLevel() - entry.previousWantedLevel();
        }
        UUID playerId = criminalRecord.getOwnerUniqueIdentifier();

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()));
        placeholders.put("%outstanding_points%", String.valueOf(outstandingPoints));
        placeholders.put("%remaining%", DurationUtil.format(remainingMs(plugin, playerId)));
        placeholders.put("%debt%", Cents.format(plugin.getPayoutService(), DebtPlaceholders.owedBy(plugin, playerId)));
        return new ScreenText<>(plugin.getPlayerFileMenuConfig(), placeholders);
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        ScreenText<PlayerFileMenuSettings> text = text();
        PlayerFileMenuSettings settings = text.settings();
        UUID playerId = criminalRecord.getOwnerUniqueIdentifier();
        PlayerFileActions.Target target = target(viewer);
        List<CaseFind.Entry<Investigation<?, ?>>> cases = plugin.findInvestigationManager()
                .map(manager -> CaseFind.involving(manager, playerId)).orElse(null);

        List<DialogBody> body = new ArrayList<>();
        body.add(MenuDialogs.text(current, text.text(settings.wantedMiniMessage())));
        body.add(MenuDialogs.text(current, text.text(jailLine(settings, target))));
        body.add(MenuDialogs.text(current, text.text(settings.unpaidDebtMiniMessage())));
        if (cases != null) {
            body.add(MenuDialogs.text(current, text.text(settings.casesMiniMessage(), Map.of(
                    "%suspect_count%", String.valueOf(PlayerFileCases.count(cases, CaseRole.SUSPECT)),
                    "%victim_count%", String.valueOf(PlayerFileCases.count(cases, CaseRole.VICTIM)),
                    "%detective_count%", String.valueOf(PlayerFileCases.count(cases, CaseRole.DETECTIVE))))));
        }
        for (Component line : killLines(text)) {
            body.add(MenuDialogs.text(current, line));
        }

        List<MenuButton> buttons = new ArrayList<>();
        buttons.add(cases == null || !mayOpen(viewer) ? null : MenuDialogs.button(current, ButtonRole.OPEN,
                text.text(settings.casesLabel(), Map.of("%count%", String.valueOf(cases.size()))), null,
                (player, _) -> openCases(player)));
        buttons.add(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.wantedPointsLabel()), null,
                (player, _) -> WantedLevelHistoryMenu.open(player, plugin, criminalRecord, playerName,
                        MenuNavigator.Placement.ON_TOP)));
        buttons.add(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.jailHistoryLabel()), null,
                (player, _) -> JailHistoryMenu.open(player, plugin, criminalRecord, playerName,
                        MenuNavigator.Placement.ON_TOP)));
        buttons.add(debtsButton(current, text));
        for (Action action : PlayerFileActions.shown(viewer::hasPermission, target)) {
            buttons.add(actionButton(current, text, action));
        }

        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                body,
                List.of(),
                buttons,
                MenuDialogs.backExit(current, viewer));
    }

    /** What the file knows about the player, as the viewer sees it now. */
    private @NotNull PlayerFileActions.Target target(@NotNull Player asking) {
        UUID playerId = criminalRecord.getOwnerUniqueIdentifier();
        Player online = plugin.getServer().getPlayer(playerId);
        boolean fugitive = online != null && plugin.findJailingManager()
                .map(jailing -> jailing.getFugitiveManager().isFugitive(online)).orElse(false);
        return new PlayerFileActions.Target(
                asking.getUniqueId().equals(playerId),
                online != null,
                remainingMs(plugin, playerId) > 0L,
                fugitive,
                criminalRecord.getWantedLevel() > 0,
                DebtPlaceholders.owedBy(plugin, playerId) > 0L);
    }

    private @NotNull String jailLine(@NotNull PlayerFileMenuSettings settings, @NotNull PlayerFileActions.Target target) {
        if (target.fugitive()) {
            return settings.jailFugitiveMiniMessage();
        }
        return target.serving() ? settings.jailServingMiniMessage() : settings.jailFreeMiniMessage();
    }

    /**
     * The kill limit lines, from {@code kill-limit-config.yml}: the total, then one line per victim
     * with the most kills first. A limit switched off has no line.
     */
    private @NotNull List<Component> killLines(@NotNull ScreenText<PlayerFileMenuSettings> text) {
        KillLimitConfig limits = plugin.findKillLimitConfig().orElse(null);
        KillCounts counts = plugin.findKillLimitManager()
                .map(manager -> manager.killsOf(criminalRecord.getOwnerUniqueIdentifier())).orElse(null);
        if (limits == null || counts == null) {
            return List.of();
        }
        PlayerFileMenuSettings settings = text.settings();

        List<Component> lines = new ArrayList<>();
        if (limits.getTotalKillLimit() > 0) {
            lines.add(text.text(settings.killsTotalMiniMessage(), Map.of(
                    "%kills%", String.valueOf(counts.total()),
                    "%limit%", String.valueOf(limits.getTotalKillLimit()),
                    "%decay%", DurationUtil.format(limits.getTotalDecayMillis()))));
        }
        if (limits.getPerVictimKillLimit() > 0) {
            String decay = DurationUtil.format(limits.getPerVictimDecayMillis());
            String limit = String.valueOf(limits.getPerVictimKillLimit());
            counts.perVictim().entrySet().stream()
                    .map(entry -> Map.entry(PlayerNames.displayName(entry.getKey()), entry.getValue()))
                    .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                            .thenComparing(Map.Entry.comparingByKey()))
                    .forEach(entry -> lines.add(text.text(settings.killsVictimMiniMessage(), Map.of(
                            "%victim%", entry.getKey(),
                            "%kills%", String.valueOf(entry.getValue()),
                            "%limit%", limit,
                            "%decay%", decay))));
        }
        return lines;
    }

    /** Debts, for a viewer who may see other players' debts once the debts have loaded. */
    private @Nullable MenuButton debtsButton(@NotNull DialogStyle style, @NotNull ScreenText<PlayerFileMenuSettings> text) {
        FineDebts debts = plugin.findFineDebts().orElse(null);
        if (debts == null || !OutstandingDebtsMenu.PERMISSION.has(viewer)) {
            return null;
        }
        UUID playerId = criminalRecord.getOwnerUniqueIdentifier();
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().debtsLabel(),
                        Map.of("%count%", String.valueOf(debts.outstandingDebts(playerId).size()))), null,
                (player, _) -> openDebts(player));
    }

    private @Nullable MenuButton actionButton(@NotNull DialogStyle style, @NotNull ScreenText<PlayerFileMenuSettings> text,
                                             @NotNull Action action) {
        PlayerFileMenuSettings settings = text.settings();
        UUID playerId = criminalRecord.getOwnerUniqueIdentifier();
        ButtonRole role = switch (action) {
            case FILE_CHARGES, SEND_TO_JAIL, ADJUST_SENTENCE -> ButtonRole.OPEN;
            case TRACK -> ButtonRole.ACTION;
            case CLEAR_WANTED_POINTS, FORGIVE_ALL, RELEASE -> ButtonRole.IRREVERSIBLE;
        };
        String label = switch (action) {
            case FILE_CHARGES -> settings.fileChargesLabel();
            case SEND_TO_JAIL -> settings.sendToJailLabel();
            case TRACK -> PlayerActionConfirmMenu.trackKind(plugin, viewer, playerId) == PlayerActionConfirmMenu.Kind.STOP_TRACK
                    ? settings.stopTrackLabel() : settings.trackLabel();
            case CLEAR_WANTED_POINTS -> settings.clearWantedLabel();
            case FORGIVE_ALL -> settings.forgiveLabel();
            case ADJUST_SENTENCE -> settings.adjustSentenceLabel();
            case RELEASE -> settings.releaseLabel();
        };
        return MenuDialogs.button(style, role, text.text(label), null, viewer,
                player -> PlayerFileActions.permitted(action, player::hasPermission),
                (player, _) -> startAction(player, action));
    }

    /** The cases screen and the debts screen below ask for their own nodes. */
    private void openCases(@NotNull Player player) {
        InvestigationManager cases = plugin.findInvestigationManager().orElse(null);
        if (cases == null) {
            refuse(player, plugin.getDialogStyle().notReadyStatus());
            return;
        }
        PlayerFileCasesMenu.open(player, plugin, cases, criminalRecord.getOwnerUniqueIdentifier(), playerName);
    }

    private void openDebts(@NotNull Player player) {
        FineDebts debts = plugin.findFineDebts().orElse(null);
        if (debts == null) {
            refuse(player, plugin.getDialogStyle().notReadyStatus());
            return;
        }
        PlayerDebtsMenu.open(player, plugin, debts, criminalRecord.getOwnerUniqueIdentifier(), playerName);
    }

    /**
     * Opens what an action leads to. Whether the action still applies is asked again, since it can
     * change while the file sits open; the button asks for the action's permission.
     */
    private void startAction(@NotNull Player player, @NotNull Action action) {
        ScreenText<PlayerFileMenuSettings> text = text();
        if (!PlayerFileActions.applies(action, target(player))) {
            refuse(player, text.text(text.settings().noLongerAppliesStatus()));
            return;
        }
        UUID playerId = criminalRecord.getOwnerUniqueIdentifier();
        switch (action) {
            case FILE_CHARGES -> WantedCreateMenu.open(player, plugin, playerId, playerName, MenuNavigator.Placement.ON_TOP);
            case SEND_TO_JAIL -> sendToJail(player, playerId);
            case TRACK -> PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName,
                    PlayerActionConfirmMenu.trackKind(plugin, player, playerId));
            case CLEAR_WANTED_POINTS -> PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName,
                    PlayerActionConfirmMenu.Kind.CLEAR_WANTED_POINTS);
            case FORGIVE_ALL -> PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName,
                    PlayerActionConfirmMenu.Kind.FORGIVE_ALL);
            case ADJUST_SENTENCE -> AdjustSentenceMenu.open(player, plugin, criminalRecord, playerName);
            case RELEASE -> PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName,
                    PlayerActionConfirmMenu.Kind.RELEASE);
        }
    }

    /** Opens the jail list on top of the file, as {@code /hs admin jail} opens it. */
    private void sendToJail(@NotNull Player staff, @NotNull UUID playerId) {
        ScreenText<PlayerFileMenuSettings> text = text();
        Player target = plugin.getServer().getPlayer(playerId);
        if (target == null) {
            refuse(staff, text.text(text.settings().noLongerAppliesStatus()));
            return;
        }
        List<Region> jailRegions = new ArrayList<>(plugin.getPoliceRegionManager().getPoliceRegions(PoliceFlagType.JAIL));
        if (jailRegions.isEmpty()) {
            refuse(staff, text.text(text.settings().noJailsStatus()));
            return;
        }
        JailListMenu.open(plugin, staff, target, jailRegions, MenuNavigator.Placement.ON_TOP);
    }

    private void refuse(@NotNull Player player, @NotNull Component reason) {
        MenuNavigator.replace(player, reopen(), StatusLine.error(reason));
    }
}
