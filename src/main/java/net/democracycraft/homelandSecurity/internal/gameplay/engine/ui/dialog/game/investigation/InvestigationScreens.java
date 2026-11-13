package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.democracycraft.homelandSecurity.internal.util.NameLookups;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Opens the screen for one investigation.
 * <p>
 * The victim's name is resolved first, because the case screen names them throughout and a menu
 * built before the answer arrives says "Unknown" for good. Every way of opening a case goes through
 * here, so each one gets the same lookup and the same hop back to the main thread.
 */
public final class InvestigationScreens {

    private InvestigationScreens() {
    }

    /**
     * Opens a case where {@code placement} says: on top of whatever the player is looking at, so
     * Back returns there, or as the start of a fresh trail for a command that opens the case directly.
     */
    public static void open(
            @NotNull Player player,
            @NotNull HomelandSecurity plugin,
            @NotNull Investigation<?, ?> investigation,
            @NotNull MenuNavigator.Placement placement) {
        if (!(investigation instanceof MurderInvestigation murder)) {
            return;
        }
        MenuNavigator.show(plugin, player, placement, pending(plugin, player, murder, false));
    }

    /**
     * Opens a case read-only, where {@code placement} says: on top of whatever the player is looking
     * at, so Back returns there, or as a fresh trail for a command.
     * Nothing on the screen or under it changes the case: close, drop, void and the steps screen's
     * track are left out. Used for review from the Voided list, and for another detective's case on
     * the case board. The case can be one read back for review and never registered.
     */
    public static void openForReview(
            @NotNull Player player,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, player, placement, pending(plugin, player, investigation, true));
    }

    /**
     * The case screen as a value, for a confirmation whose action leads to the case, such as
     * claiming it: {@code Outcome.next} opens it on top of the screen under the confirmation.
     */
    static @NotNull Pending<?> load(
            @NotNull Player player,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation) {
        return pending(plugin, player, investigation, false);
    }

    /**
     * Whether a case screen may change the case it shows. It may not when it was opened for review,
     * or when the case on it is no longer the copy the manager holds: voided, deleted, or replaced
     * by a reinstate while the screen sat open. The case screen and the steps screen under it both
     * ask this, so they cannot disagree.
     *
     * @param openedForReview whether the screen was opened read-only
     */
    public static boolean mayChange(
            boolean openedForReview,
            @NotNull InvestigationManager investigationManager,
            @NotNull Investigation<?, ?> investigation) {
        return !openedForReview
                && investigationManager.getInvestigation(investigation.getUniqueIdentifier()) == investigation;
    }

    /**
     * Every placeholder the case screen's file is bound with: the case's own, its title as plain
     * text, and the victim's name.
     */
    public static @NotNull Map<String, String> casePlaceholders(@NotNull MurderInvestigation investigation,
                                                         @NotNull String victimName) {
        Map<String, String> values = new HashMap<>(investigation.getPlaceholders());
        values.put("%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        values.put("%victim_name%", victimName);
        return values;
    }

    /**
     * The red line shown when a button that changes the case is clicked after the case changed
     * under the screen. The case screen and the steps screen both show it, from the case screen's
     * file, so they say the same thing.
     *
     * @param casePlaceholders from {@link #casePlaceholders}
     */
    public static @NotNull StatusLine staleStatus(@NotNull HomelandSecurity plugin,
                                           @NotNull Map<String, String> casePlaceholders) {
        MurderInvestigationMenuSettings settings =
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig();
        return StatusLine.error(new ScreenText<>(settings, casePlaceholders).text(settings.staleStatusMiniMessage()));
    }

    /**
     * The case screen for a case opened read-only, from a victim name the caller has already
     * resolved. For a caller that loads the case itself and so composes the lookup with its own
     * load, such as the void review screen reading a voided case back; it returns what a
     * {@code show} build returns. Main thread.
     *
     * @param names the lookup of {@code murder}'s victim, from {@code NameLookups.players}
     */
    public static @NotNull Opening reviewScreen(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull MurderInvestigation murder,
            @NotNull Map<UUID, String> names) {
        return screen(plugin, player, murder, true, names);
    }

    /**
     * The case screen, once the victim's name is known. The build runs on the main thread, where the
     * name's local fallback may read Bukkit state.
     */
    private static @NotNull Pending<Map<UUID, String>> pending(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull MurderInvestigation murder,
            boolean openedForReview) {
        UUID victimId = murder.getVictim().getUniqueIdentifier();
        return new Pending<>(NameLookups.players(plugin, List.of(victimId)),
                names -> screen(plugin, player, murder, openedForReview, names));
    }

    private static @NotNull Opening screen(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull MurderInvestigation murder,
            boolean openedForReview,
            @NotNull Map<UUID, String> names) {
        UUID victimId = murder.getVictim().getUniqueIdentifier();
        return Opening.screen(new MurderInvestigationMenu(plugin, murder,
                PlayerNames.displayName(victimId, names.get(victimId)), player, openedForReview));
    }
}
