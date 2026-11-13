package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationCorpseClueMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.CorpseHead;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * One body, opened from a row of {@link MurderInvestigationClueListMenu}. The head comes from
 * {@link CorpseHead#of}.
 */
public class InvestigationCorpseClueMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Corpse<?> clue;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<InvestigationCorpseClueMenuSettings> text;

    /**
     * @param placeholders the clue's values, bound by the evidence list
     */
    public InvestigationCorpseClueMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Corpse<?> clue,
            @NotNull Map<String, String> placeholders,
            @NotNull Player viewer
    ) {
        this(plugin, clue, viewer, new ScreenText<>(
                plugin.getInvestigationMenuConfigProvider().getInvestigationCorpseClueMenuConfig(), placeholders));
    }

    private InvestigationCorpseClueMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Corpse<?> clue,
            @NotNull Player viewer,
            @NotNull ScreenText<InvestigationCorpseClueMenuSettings> text
    ) {
        this.plugin = plugin;
        this.clue = clue;
        this.viewer = viewer;
        this.text = text;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new InvestigationCorpseClueMenu(plugin, clue, viewer, text);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        InvestigationCorpseClueMenuSettings settings = text.settings();
        DialogStyle current = plugin.getDialogStyle();
        Component owner = text.text(settings.ownerInfoMiniMessage(),
                Map.of("%owner_name%", PlayerNames.displayName(clue.getClueOwnerUniqueIdentifier())));
        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                // The head is left out when the corpse has no skin on record.
                Arrays.asList(
                        MenuDialogs.text(current, text.text(settings.clueNameMiniMessage())),
                        CorpseHead.of(clue, settings.corpseHeadDisplayHeight(),
                                settings.corpseHeadDisplayWidth()),
                        MenuDialogs.text(current, text.text(settings.clueDescriptionMiniMessage())),
                        MenuDialogs.text(current, owner)),
                List.of(),
                List.of(),
                MenuDialogs.backExit(current, viewer));
    }
}
