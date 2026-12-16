package com.minecraftcitiesnetwork.homelandsecurity.record;

import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationRows;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardContents;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.SingleCaseScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What a record says about one case: its state, when it opened and how many clues it holds.
 * <p>
 * Open Investigation is there only for a viewer whose case board would open the case
 * ({@link CaseBoardContents#opensFor}). It looks the case up again and opens it the way their case
 * board would, through {@code CaseScreens.openById}.
 * <p>
 * Its ways in need different nodes - a record's case list the record's rule, Player File Cases
 * {@code record.criminal.other}, Admin Search {@code search}, the audit {@code audit} on a record the
 * viewer may read - so the screen is gated by whichever its opener hands it.
 */
public class RecordInvestigationEntryMenu implements SingleCaseScreen {

    private final @NotNull RecordHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull Investigation<?, ?> investigation;
    private final @NotNull String playerName;
    private final @NotNull Predicate<Player> mayRead;
    private final @NotNull ScreenText<RecordInvestigationEntryMenuSettings> text;

    private RecordInvestigationEntryMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull Investigation<?, ?> investigation,
            @NotNull String playerName,
            @NotNull Predicate<Player> mayRead) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.investigation = investigation;
        this.playerName = playerName;
        this.mayRead = mayRead;
        this.text = new ScreenText<>(plugin.recordInvestigationEntryMenuConfig(),
                entryPlaceholders(investigation, playerName));
    }

    /**
     * Opens the entry on top of the screen the viewer is on.
     *
     * @param mayRead the opener's gate, such as the record's own rule or the admin search's node
     */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin,
                            @NotNull Investigation<?, ?> investigation, @NotNull String playerName,
                            @NotNull Predicate<Player> mayRead) {
        MenuNavigator.open(viewer, new RecordInvestigationEntryMenu(plugin, viewer, investigation, playerName, mayRead));
    }

    /** The placeholders the entry's text is rendered from. */
    private static @NotNull Map<String, String> entryPlaceholders(
            @NotNull Investigation<?, ?> investigation,
            @NotNull String playerName
    ) {
        Map<String, String> placeholders = new HashMap<>(investigation.placeholders());
        placeholders.putAll(InvestigationRows.values(investigation));
        placeholders.put("%player_name%", playerName);
        placeholders.put("%clue_count%", String.valueOf(investigation.clues().size()));
        return placeholders;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new RecordInvestigationEntryMenu(plugin, viewer, investigation, playerName, mayRead);
    }

    /** The gate its opener handed it. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return mayRead.test(player);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        // The styled parts compose into the template before parsing, so the status colour applies.
        Component detail = text.text(MiniMessageUtil.composeTemplate(
                text.settings().entryDetailMiniMessage(), InvestigationRows.styled(investigation)));
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, detail)),
                List.of(),
                List.of(openInvestigationButton(current)),
                MenuDialogs.backExit(current, viewer));
    }

    /** Left out for a viewer whose case board would not open the case. */
    private @NotNull MenuButton openInvestigationButton(@NotNull DialogStyle current) {
        return MenuDialogs.button(current, ButtonRole.OPEN, text.text(text.settings().openInvestigationLabel()),
                viewer, player -> CaseBoardContents.opensFor(player, investigation),
                (player, _) -> CaseScreens.openById(player, plugin.investigationHost(), investigation.uniqueIdentifier(), playerName,
                        mayRead));
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.uniqueIdentifier();
    }
}
