package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.search;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.InvestigationScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game.ClueSearchInitMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.CorpseHead;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.SingleCaseScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The screen a detective sees on clicking a body: the body, and a button that starts the search.
 * Starting the search closes the screen.
 */
public class ClueSearchInitMenu implements SingleCaseScreen {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Corpse<?> corpse;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<ClueSearchInitMenuSettings> text;

    /**
     * @param placeholders the case's and the body's values, keyed with their percent signs
     */
    public ClueSearchInitMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Corpse<?> corpse,
            @NotNull MurderInvestigation investigation,
            @NotNull Player viewer,
            @NotNull Map<String, String> placeholders
    ) {
        this(plugin, corpse, investigation, viewer, new ScreenText<>(plugin.getClueSearchInitMenuConfig(), placeholders));
    }

    private ClueSearchInitMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Corpse<?> corpse,
            @NotNull MurderInvestigation investigation,
            @NotNull Player viewer,
            @NotNull ScreenText<ClueSearchInitMenuSettings> text
    ) {
        this.plugin = plugin;
        this.corpse = corpse;
        this.investigation = investigation;
        this.viewer = viewer;
        this.text = text;
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        ClueSearchInitMenuSettings settings = text.settings();
        Component owner = text.text(settings.ownerInfoMiniMessage(),
                Map.of("%owner_name%", PlayerNames.displayName(corpse.getClueOwnerUniqueIdentifier())));
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                // The head is left out when the corpse has no skin on record.
                Arrays.asList(
                        MenuDialogs.text(current, text.text(settings.clueNameMiniMessage())),
                        CorpseHead.of(corpse, settings.corpseHeadDisplayHeight(), settings.corpseHeadDisplayWidth()),
                        MenuDialogs.text(current, text.text(settings.clueDescriptionMiniMessage())),
                        MenuDialogs.text(current, owner)),
                List.of(),
                Arrays.asList(searchable(viewer) ? MenuDialogs.button(current, ButtonRole.ACTION,
                        text.text(settings.startSearchLabel()), text.text(settings.startSearchButtonTooltip()),
                        (player, _) -> startSearch(player)) : null),
                MenuDialogs.backExit(current, viewer));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ClueSearchInitMenu(plugin, corpse, investigation, viewer, text);
    }

    /** What a corpse click asks before it offers the search. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return HomelandSecurityPermission.DETECTIVE.has(player);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    /**
     * What the corpse asked before it opened this screen, asked again: the case is still open and
     * live, and the player is on it. A case gone back to reported, gone cold or voided meanwhile is
     * never searched.
     */
    private boolean searchable(@NotNull Player player) {
        return investigation.getStatus() == InvestigationStatus.OPEN
                && investigation.isDetective(player.getUniqueId())
                && InvestigationScreens.mayChange(false, plugin.getInvestigationManager(), investigation);
    }

    private void startSearch(@NotNull Player player) {
        if (!searchable(player)) {
            String victimName = PlayerNames.displayName(investigation.getVictim().getUniqueIdentifier());
            MenuNavigator.complete(player, investigation.getStatus() == InvestigationStatus.SEARCHED
                    ? StatusLine.error(text.text(text.settings().alreadySearchedStatus()))
                    : InvestigationScreens.staleStatus(plugin,
                            InvestigationScreens.casePlaceholders(investigation, victimName)));
            return;
        }
        if (plugin.getMinigameManager().isInMinigame(player)) {
            MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().inMinigameStatus())));
            return;
        }

        new MurderClueCaptureMinigame(plugin, player, investigation, plugin.getMurderClueCaptureMinigameConfig())
                .start();
        player.closeInventory();
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
