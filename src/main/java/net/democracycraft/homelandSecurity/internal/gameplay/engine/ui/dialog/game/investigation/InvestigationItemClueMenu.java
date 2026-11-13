package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationItemClueMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * One item of evidence, opened from a row of {@link MurderInvestigationClueListMenu}.
 */
public class InvestigationItemClueMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull ItemClue clue;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<InvestigationItemClueMenuSettings> text;

    /**
     * @param placeholders the clue's values, bound by the evidence list
     */
    public InvestigationItemClueMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull ItemClue clue,
            @NotNull Map<String, String> placeholders,
            @NotNull Player viewer
    ) {
        this.plugin = plugin;
        this.clue = clue;
        this.viewer = viewer;
        this.text = new ScreenText<>(plugin.getInvestigationMenuConfigProvider().getInvestigationItemClueMenuConfig(),
                placeholders);
    }

    private InvestigationItemClueMenu(@NotNull HomelandSecurity plugin, @NotNull ItemClue clue,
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
    public @NotNull Dialog render(@Nullable StatusLine status) {
        InvestigationItemClueMenuSettings settings = text.settings();
        DialogStyle current = plugin.getDialogStyle();
        Component owner = text.text(settings.ownerInfoMiniMessage(),
                Map.of("%owner_name%", PlayerNames.displayName(clue.getClueOwnerUniqueIdentifier())));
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
        return DialogBody.item(clue.getItem())
                .height(settings.itemClueDisplayHeight())
                .width(settings.itemClueDisplayWidth())
                .showDecorations(true)
                .showTooltip(true)
                .build();
    }
}
