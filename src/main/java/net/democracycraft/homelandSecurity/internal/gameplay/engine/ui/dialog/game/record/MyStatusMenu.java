package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.data.config.game.KillLimitConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.CombatState;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.MyStatusMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.duel.DuelChallengeMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.SurrenderConfirmMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.SurrenderService;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.gameplay.record.KillCounts;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * A player's own status: wanted points, the sentence and fines a jailing would bring, unpaid fines,
 * and the kills counted against them. From here they open their wanted points and debts, challenge
 * someone to a duel, turn themselves in where they may, and switch consent.
 */
public class MyStatusMenu implements NavigableMenu {

    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<MyStatusMenuSettings> text;

    private MyStatusMenu(@NotNull CriminalRecord criminalRecord, @NotNull HomelandSecurity plugin,
                         @NotNull Player viewer) {
        this.criminalRecord = criminalRecord;
        this.plugin = plugin;
        this.viewer = viewer;
        this.text = new ScreenText<>(plugin.getMyStatusMenuConfig(), Map.of("%player_name%", viewer.getName()));
    }

    /** Loads the viewer's record, then opens the screen where {@code placement} says. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement,
                plugin.getPlayerRecordManager().getOrCreateCriminalRecord(viewer.getUniqueId()),
                record -> Opening.screen(new MyStatusMenu(record, plugin, viewer)));
    }

    /** Opens the screen for a record already in hand, where {@code placement} says. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull CriminalRecord criminalRecord, @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, CompletableFuture.completedFuture(criminalRecord),
                record -> Opening.screen(new MyStatusMenu(record, plugin, viewer)));
    }

    /**
     * Whether Turn Yourself In is offered: the player may surrender, is standing in a processing room
     * with a jail bound to it, and the surrender rules allow it now. The same checks the surrender
     * screen makes before it opens.
     *
     * @param permitted        whether the player holds the surrender permission
     * @param inProcessingRoom whether they are standing in a processing room
     * @param jailBound        whether that room has a jail bound to it
     * @param availability     what the surrender rules say, or null when they could not be asked
     */
    static boolean offersSurrender(boolean permitted, boolean inProcessingRoom, boolean jailBound,
                                   @Nullable SurrenderService.Availability availability) {
        return permitted && inProcessingRoom && jailBound && availability == SurrenderService.Availability.ALLOWED;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new MyStatusMenu(criminalRecord, plugin, viewer);
    }

    @Override
    public @NotNull Component subject() {
        return text.text(text.settings().backSubject());
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        MyStatusMenuSettings settings = text.settings();
        Map<String, String> values = values();

        List<DialogBody> body = new ArrayList<>();
        for (String template : List.of(settings.wantedLevelMiniMessage(), settings.outstandingPointsMiniMessage(),
                settings.nextSentenceMiniMessage(), settings.jailingFinesMiniMessage(),
                settings.unpaidDebtMiniMessage())) {
            body.add(MenuDialogs.text(current, text.text(template, values)));
        }
        killLines().forEach(line -> body.add(MenuDialogs.text(current, line)));

        boolean consented = plugin.getKillConsentManager().hasConsented(viewer.getUniqueId());
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                body,
                List.of(),
                Arrays.asList(
                        MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.wantedPointsLabel()), null,
                                (player, _) -> WantedLevelHistoryMenu.open(player, plugin, criminalRecord,
                                        viewer.getName(), MenuNavigator.Placement.ON_TOP)),
                        myDebtsButton(current),
                        duelButton(current),
                        surrenderButton(current),
                        MenuDialogs.button(current, ButtonRole.SETTING,
                                text.text(consented ? settings.consentOnLabel() : settings.consentOffLabel()), null,
                                (player, _) -> switchConsent(player))),
                MenuDialogs.backExit(current, viewer));
    }

    /** The placeholders of the status lines. */
    private @NotNull Map<String, String> values() {
        List<WantedLevelHistoryEntryDto> outstanding = WantedChargeLedger.outstandingEntries(criminalRecord);
        int outstandingPoints = 0;
        for (WantedLevelHistoryEntryDto entry : outstanding) {
            outstandingPoints += entry.newWantedLevel() - entry.previousWantedLevel();
        }
        long sentenceMs = sentenceMs();
        long owed = DebtPlaceholders.owedBy(plugin, viewer.getUniqueId());
        return Map.of(
                "%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()),
                "%outstanding_points%", String.valueOf(outstandingPoints),
                "%sentence%", sentenceMs > 0L ? DurationUtil.format(sentenceMs) : text.settings().noneText(),
                "%fines%", Cents.format(plugin.getPayoutService(), WantedChargeLedger.fineCents(outstanding)),
                "%debt%", Cents.format(plugin.getPayoutService(), owed));
    }

    /**
     * The sentence a jailing would give now, the figure the jail screen opens on. A fugitive goes back
     * to the sentence they ran from, which only the surrender service knows; until it has started the
     * outstanding wanted points are added up directly.
     */
    private long sentenceMs() {
        return plugin.findSurrenderService()
                .map(surrenders -> surrenders.arrestSentenceMsFor(viewer, criminalRecord))
                .orElseGet(() -> {
                    int minutesPerUntimedPoint = WantedChargeLedger.minutesPerUntimedPoint(
                            () -> plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig());
                    return TimeUnit.MINUTES.toMillis(
                            WantedChargeLedger.outstandingSentenceMinutes(criminalRecord, minutesPerUntimedPoint));
                });
    }

    /**
     * The kill limit lines, from {@code kill-limit-config.yml}: the total, then one line per victim
     * with the most kills first. A limit switched off has no line.
     */
    private @NotNull List<Component> killLines() {
        KillLimitConfig limits = plugin.findKillLimitConfig().orElse(null);
        return plugin.findKillLimitManager().filter(_ -> limits != null).map(manager -> {
            KillCounts counts = manager.killsOf(viewer.getUniqueId());
            MyStatusMenuSettings settings = text.settings();

            List<Component> lines = new ArrayList<>();
            if (limits.getTotalKillLimit() > 0) {
                lines.add(text.text(settings.killsTotalMiniMessage(), Map.of(
                        "%kills%", String.valueOf(counts.total()),
                        "%limit%", String.valueOf(limits.getTotalKillLimit()),
                        "%decay%", DurationUtil.format(limits.getTotalDecayMillis()))));
            }
            if (limits.getPerVictimKillLimit() > 0) {
                String decay = DurationUtil.format(limits.getPerVictimDecayMillis());
                counts.perVictim().entrySet().stream()
                        .map(entry -> Map.entry(PlayerNames.displayName(entry.getKey()), entry.getValue()))
                        .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                                .thenComparing(Map.Entry.comparingByKey()))
                        .forEach(entry -> lines.add(text.text(settings.killsVictimMiniMessage(), Map.of(
                                "%victim%", entry.getKey(),
                                "%kills%", String.valueOf(entry.getValue()),
                                "%limit%", String.valueOf(limits.getPerVictimKillLimit()),
                                "%decay%", decay))));
            }
            return lines;
        }).orElse(List.of());
    }

    /** My Debts, for a player who may open it once the debts have loaded. */
    private @Nullable MenuButton myDebtsButton(@NotNull DialogStyle style) {
        if (!MyDebtsMenu.PERMISSION.has(viewer) || plugin.findFineDebts().isEmpty()) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().myDebtsLabel()), null,
                (player, _) -> MyDebtsMenu.open(player, plugin, MenuNavigator.Placement.ON_TOP));
    }

    /** Challenge to a Duel, for a player who may duel. */
    private @Nullable MenuButton duelButton(@NotNull DialogStyle style) {
        if (!DuelChallengeMenu.PERMISSION.has(viewer)) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().duelLabel()), null,
                (player, _) -> DuelChallengeMenu.open(player, plugin, MenuNavigator.Placement.ON_TOP));
    }

    private @Nullable MenuButton surrenderButton(@NotNull DialogStyle style) {
        if (surrenderRoom() == null) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().surrenderLabel()), null,
                (player, _) -> openSurrender(player));
    }

    /** The processing room the viewer may turn themselves in at right now, or null. */
    private @Nullable Region surrenderRoom() {
        if (!SurrenderConfirmMenu.PERMISSION.has(viewer)) {
            return null;
        }
        SurrenderService surrenders = plugin.findSurrenderService().orElse(null);
        if (surrenders == null) {
            return null;
        }
        Optional<Region> inRoom = surrenders.processingRoomAt(viewer);
        if (inRoom.isEmpty()) {
            return null;
        }
        Region room = inRoom.get();
        boolean jailBound = plugin.findJailingManager()
                .map(jailing -> jailing.findJailForProcessingRoom(room).isPresent())
                .orElse(false);
        return offersSurrender(true, true, jailBound, surrenders.availabilityFor(viewer, criminalRecord)) ? room : null;
    }

    private void openSurrender(@NotNull Player player) {
        Region room = surrenderRoom();
        if (room == null) {
            refuse(player, text.settings().surrenderUnavailableStatus());
            return;
        }
        SurrenderConfirmMenu.open(plugin, player, room, false, MenuNavigator.Placement.ON_TOP);
    }

    private void switchConsent(@NotNull Player player) {
        if (CombatState.isInCombat(plugin.getFightManager(), plugin.getServer(), player.getUniqueId())) {
            refuse(player, text.settings().consentInCombatStatus());
            return;
        }
        boolean consented = !plugin.getKillConsentManager().hasConsented(player.getUniqueId());
        plugin.getKillConsentManager().setConsenting(player, consented);
        MenuNavigator.replace(player, reopen(), StatusLine.ok(text.text(consented
                ? text.settings().consentOnStatus() : text.settings().consentOffStatus())));
    }

    private void refuse(@NotNull Player player, @NotNull String template) {
        MenuNavigator.replace(player, reopen(), StatusLine.error(text.text(template)));
    }
}
