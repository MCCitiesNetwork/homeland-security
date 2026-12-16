package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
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
 * One item of evidence, opened from a row of {@link MurderInvestigationClueListMenu}.
 */
public class InvestigationItemClueMenu implements NavigableMenu {

    private final @NotNull InvestigationHost plugin;
    private final @NotNull ItemClue clue;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<InvestigationItemClueMenuSettings> text;

    /**
     * @param placeholders the clue's values, bound by the evidence list
     */
    public InvestigationItemClueMenu(
            @NotNull InvestigationHost plugin,
            @NotNull ItemClue clue,
            @NotNull Map<String, String> placeholders,
            @NotNull Player viewer
    ) {
        this.plugin = plugin;
        this.clue = clue;
        this.viewer = viewer;
        this.text = new ScreenText<>(plugin.investigationMenuConfigProvider().investigationItemClueMenuConfig(),
                placeholders);
    }

    private InvestigationItemClueMenu(@NotNull InvestigationHost plugin, @NotNull ItemClue clue,
                                      @NotNull Player viewer,
                                      @NotNull ScreenText<InvestigationItemClueMenuSettings> text) {
        this.plugin = plugin;
        this.clue = clue;
        this.viewer = viewer;
        this.text = text;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new InvestigationItemClueMenu(plugin, clue, viewer, text);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        InvestigationItemClueMenuSettings settings = text.settings();
        DialogStyle current = plugin.dialogStyle();
        Component owner = text.text(settings.ownerInfoMiniMessage(),
                Map.of("%owner_name%", PlayerNames.displayName(clue.clueOwnerUniqueIdentifier())));
        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(
                        MenuDialogs.text(current, text.text(settings.clueNameMiniMessage())),
                        itemDisplay(settings),
                        MenuDialogs.text(current, text.text(settings.clueDescriptionMiniMessage())),
                        MenuDialogs.text(current, owner)),
                List.of(),
                List.of(),
                MenuDialogs.backExit(current, viewer));
    }

    private @NotNull DialogBody itemDisplay(@NotNull InvestigationItemClueMenuSettings settings) {
        return DialogBody.item(clue.item())
                .height(settings.itemClueDisplayHeight())
                .width(settings.itemClueDisplayWidth())
                .showDecorations(true)
                .showTooltip(true)
                .build();
    }
}
