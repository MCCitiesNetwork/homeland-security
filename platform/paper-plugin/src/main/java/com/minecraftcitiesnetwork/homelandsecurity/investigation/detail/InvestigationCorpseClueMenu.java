package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.CorpseHead;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * One body, opened from a row of {@link MurderInvestigationClueListMenu}. The head comes from
 * {@link CorpseHead#of}.
 */
public class InvestigationCorpseClueMenu implements NavigableMenu {

    private final @NotNull InvestigationHost plugin;
    private final @NotNull Corpse<?> clue;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<InvestigationCorpseClueMenuSettings> text;

    /**
     * @param placeholders the clue's values, bound by the evidence list
     */
    public InvestigationCorpseClueMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Corpse<?> clue,
            @NotNull Map<String, String> placeholders,
            @NotNull Player viewer
    ) {
        this(plugin, clue, viewer, new ScreenText<>(
                plugin.investigationMenuConfigProvider().investigationCorpseClueMenuConfig(), placeholders));
    }

    private InvestigationCorpseClueMenu(
            @NotNull InvestigationHost plugin,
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
    public @NotNull Dialog render(@NotNull StatusLine status) {
        InvestigationCorpseClueMenuSettings settings = text.settings();
        DialogStyle current = plugin.dialogStyle();
        Component owner = text.text(settings.ownerInfoMiniMessage(),
                Map.of("%owner_name%", PlayerNames.displayName(clue.clueOwnerUniqueIdentifier())));
        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                // The head is left out when the corpse has no skin on record.
                List.of(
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
