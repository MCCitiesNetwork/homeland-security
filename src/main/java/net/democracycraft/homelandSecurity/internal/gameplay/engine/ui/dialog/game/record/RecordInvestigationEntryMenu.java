package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.InvestigationRows;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationEntryMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardContents;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.SingleCaseScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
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

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull Investigation<?, ?> investigation;
    private final @NotNull String playerName;
    private final @NotNull Predicate<Player> mayRead;
    private final @NotNull ScreenText<RecordInvestigationEntryMenuSettings> text;

    private RecordInvestigationEntryMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull Investigation<?, ?> investigation,
            @NotNull String playerName,
            @NotNull Predicate<Player> mayRead) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.investigation = investigation;
        this.playerName = playerName;
        this.mayRead = mayRead;
        this.text = new ScreenText<>(plugin.getRecordInvestigationEntryMenuConfig(),
                entryPlaceholders(investigation, playerName));
    }

    /**
     * Opens the entry on top of the screen the viewer is on.
     *
     * @param mayRead the opener's gate, such as the record's own rule or the admin search's node
     */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull Investigation<?, ?> investigation, @NotNull String playerName,
                            @NotNull Predicate<Player> mayRead) {
        MenuNavigator.open(viewer, new RecordInvestigationEntryMenu(plugin, viewer, investigation, playerName, mayRead));
    }

    /** The placeholders the entry's text is rendered from. */
    private static @NotNull Map<String, String> entryPlaceholders(
            @NotNull Investigation<?, ?> investigation,
            @NotNull String playerName
    ) {
        Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());
        placeholders.putAll(InvestigationRows.values(investigation));
        placeholders.put("%player_name%", playerName);
        placeholders.put("%clue_count%", String.valueOf(investigation.getClues().size()));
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
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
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
                Arrays.asList(openInvestigationButton(current)),
                MenuDialogs.backExit(current, viewer));
    }

    /** Left out for a viewer whose case board would not open the case. */
    private @Nullable MenuButton openInvestigationButton(@NotNull DialogStyle current) {
        return MenuDialogs.button(current, ButtonRole.OPEN, text.text(text.settings().openInvestigationLabel()), null,
                viewer, player -> CaseBoardContents.opensFor(player, investigation),
                (player, _) -> CaseScreens.openById(player, plugin, investigation.getUniqueIdentifier(), playerName,
                        mayRead));
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
